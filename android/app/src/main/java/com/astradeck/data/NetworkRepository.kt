package com.astradeck.data

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import com.astradeck.model.TunnelProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.util.Locale

/**
 * Stores endpoint profiles and runs real reachability checks. It deliberately
 * does not start a VpnService or route packets: the WireGuard/SOCKS5 engine is a
 * separate milestone, and the UI says so.
 */
class NetworkRepository(
    context: Context,
    private val preferences: SharedPreferences,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _profiles = MutableStateFlow(loadProfiles())
    val profiles: StateFlow<List<TunnelProfile>> = _profiles.asStateFlow()

    private val _activeId = MutableStateFlow(
        preferences.getString(KEY_ACTIVE, null)?.takeIf { id -> _profiles.value.any { it.id == id } },
    )
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    private val _killSwitch = MutableStateFlow(preferences.getBoolean(KEY_KILL_SWITCH, true))
    val killSwitch: StateFlow<Boolean> = _killSwitch.asStateFlow()

    private val _testingId = MutableStateFlow<String?>(null)
    val testingId: StateFlow<String?> = _testingId.asStateFlow()

    private val _assignments = MutableStateFlow(readAssignments())
    val assignments: StateFlow<Map<String, String>> = _assignments.asStateFlow()

    fun setActive(id: String?) {
        val existing = id == null || _profiles.value.any { it.id == id }
        if (!existing) return
        _activeId.value = id
        preferences.edit().putString(KEY_ACTIVE, id).apply()
    }

    fun setKillSwitch(enabled: Boolean) {
        _killSwitch.value = enabled
        preferences.edit().putBoolean(KEY_KILL_SWITCH, enabled).apply()
    }

    fun importWireGuard(name: String, config: String): String? {
        val trimmed = config.trim()
        if (trimmed.isEmpty()) return "Paste a WireGuard configuration first."
        if (!trimmed.contains("[Interface]", ignoreCase = true) ||
            !trimmed.contains("[Peer]", ignoreCase = true)
        ) {
            return "That does not look like a WireGuard configuration."
        }
        val endpoint = trimmed.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("Endpoint", ignoreCase = true) }
            ?.substringAfter("=")
            ?.trim()
            ?: return "The configuration has no Endpoint line."
        val parsed = parseHostPort(endpoint, 51820)
        val label = name.trim().ifBlank { "WireGuard profile" }
        val redacted = trimmed.lineSequence().joinToString("\n") { line ->
            val key = line.substringBefore("=", "").trim()
            if (key.equals("PrivateKey", ignoreCase = true) ||
                key.equals("PresharedKey", ignoreCase = true)
            ) {
                "${line.substringBefore("=")}= <discarded>"
            } else {
                line
            }
        }
        val profile = TunnelProfile(
            id = "wg-${System.currentTimeMillis().toString(16)}",
            name = label,
            protocol = "WireGuard",
            host = parsed.first,
            port = parsed.second,
            statusText = "Imported · private key discarded · routing engine not installed",
            autoConnect = "Manual",
            configText = redacted,
            lastCheckedAtEpochMs = 0L,
        )
        _profiles.update { listOf(profile) + it }
        persistProfiles()
        return null
    }

    fun addProxy(name: String, uriText: String): String? {
        val raw = uriText.trim()
        if (raw.isEmpty()) return "Enter a SOCKS5 or HTTP proxy address."
        val normalized = when {
            raw.startsWith("socks5://", ignoreCase = true) -> raw
            raw.startsWith("socks5h://", ignoreCase = true) -> raw
            raw.startsWith("http://", ignoreCase = true) -> raw
            raw.startsWith("https://", ignoreCase = true) -> raw
            else -> "socks5://$raw"
        }
        val uri = runCatching { URI(normalized) }.getOrNull()
            ?: return "That proxy address could not be parsed."
        val scheme = uri.scheme?.lowercase(Locale.US).orEmpty()
        if (scheme !in setOf("socks5", "socks5h", "http", "https")) {
            return "Use a socks5://, socks5h://, or http:// address."
        }
        val host = uri.host ?: return "The proxy address has no host."
        val port = if (uri.port > 0) uri.port else if (scheme.startsWith("http")) 8080 else 1080
        val label = name.trim().ifBlank { "${scheme.uppercase(Locale.US)} proxy" }
        val profile = TunnelProfile(
            id = "proxy-${System.currentTimeMillis().toString(16)}",
            name = label,
            protocol = if (scheme.startsWith("http")) "HTTP CONNECT" else "SOCKS5",
            host = host,
            port = port,
            statusText = "Saved · routing engine not installed",
            autoConnect = "Manual",
            lastCheckedAtEpochMs = 0L,
        )
        _profiles.update { listOf(profile) + it }
        persistProfiles()
        return null
    }

    fun remove(id: String) {
        _profiles.update { list -> list.filterNot { it.id == id } }
        if (_activeId.value == id) setActive(null)
        if (_assignments.value.values.any { it == id }) {
            setAssignments(_assignments.value.filterValues { it != id })
        }
        persistProfiles()
    }

    fun assignGame(packageName: String, profileId: String?) {
        val next = _assignments.value.toMutableMap()
        if (profileId == null) next.remove(packageName) else next[packageName] = profileId
        setAssignments(next)
    }

    private fun setAssignments(map: Map<String, String>) {
        _assignments.value = map
        preferences.edit()
            .putString(KEY_ASSIGNMENTS, JSONObject(map as Map<*, *>).toString())
            .apply()
    }

    fun test(id: String) {
        val profile = _profiles.value.firstOrNull { it.id == id } ?: return
        if (_testingId.value != null) return
        _testingId.value = id
        updateProfile(id) {
            it.copy(statusText = "Testing…", latencyMs = null)
        }
        scope.launch {
            val started = SystemClock.elapsedRealtime()
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    // Resolve first so a DNS problem is distinguished from a
                    // blocked proxy port.
                    val addresses = InetAddress.getAllByName(profile.host)
                    if (addresses.isEmpty()) error("Endpoint did not resolve")
                    if (profile.protocol == "WireGuard") {
                        val connection = Http.open(
                            "https://connectivitycheck.gstatic.com/generate_204",
                            timeoutMs = 6_000,
                        )
                        try {
                            val code = connection.responseCode
                            if (code !in 200..399) error("Internet check returned HTTP $code")
                        } finally {
                            connection.disconnect()
                        }
                        val elapsed = (SystemClock.elapsedRealtime() - started).toInt()
                        "Endpoint resolves · internet $elapsed ms · no tunnel"
                    } else {
                        Socket().use { socket ->
                            socket.connect(
                                InetSocketAddress(addresses.first(), profile.port),
                                5_000,
                            )
                        }
                        val elapsed = (SystemClock.elapsedRealtime() - started).toInt()
                        "Proxy reachable · $elapsed ms · no tunnel"
                    }
                }
            }
            val elapsed = (SystemClock.elapsedRealtime() - started).toInt()
            updateProfile(id) { current ->
                val failure = result.exceptionOrNull()
                current.copy(
                    latencyMs = if (failure == null) elapsed else null,
                    statusText = failure?.let { friendlyError(it) } ?: result.getOrThrow(),
                    lastCheckedAtEpochMs = System.currentTimeMillis(),
                )
            }
            _testingId.value = null
        }
    }

    private fun updateProfile(id: String, transform: (TunnelProfile) -> TunnelProfile) {
        _profiles.update { list ->
            list.map { profile -> if (profile.id == id) transform(profile) else profile }
        }
        persistProfiles()
    }

    private fun parseHostPort(value: String, fallbackPort: Int): Pair<String, Int> {
        val cleaned = value.substringBefore(" ").trim()
        return if (cleaned.startsWith("[")) {
            val host = cleaned.substringAfter("[").substringBefore("]")
            val port = cleaned.substringAfter("]", "").removePrefix(":").toIntOrNull() ?: fallbackPort
            host to port
        } else {
            val index = cleaned.lastIndexOf(':')
            if (index > 0) {
                val host = cleaned.substring(0, index)
                val port = cleaned.substring(index + 1).toIntOrNull() ?: fallbackPort
                host to port
            } else {
                cleaned to fallbackPort
            }
        }
    }

    private fun friendlyError(error: Throwable): String {
        val message = error.message.orEmpty()
        return when {
            message.contains("resolve", ignoreCase = true) -> "Endpoint did not resolve"
            message.contains("refused", ignoreCase = true) -> "Endpoint refused the connection"
            message.contains("timed out", ignoreCase = true) -> "Endpoint timed out"
            message.contains("HTTP", ignoreCase = true) -> "Internet check failed · $message"
            message.isBlank() -> "Reachability check failed"
            else -> message
        }
    }

    private fun persistProfiles() {
        val array = JSONArray()
        _profiles.value.forEach { profile ->
            array.put(
                JSONObject().apply {
                    put("id", profile.id)
                    put("name", profile.name)
                    put("protocol", profile.protocol)
                    put("host", profile.host)
                    put("port", profile.port)
                    put("latencyMs", profile.latencyMs)
                    put("statusText", profile.statusText)
                    put("autoConnect", profile.autoConnect)
                    put("configText", profile.configText)
                    put("lastCheckedAtEpochMs", profile.lastCheckedAtEpochMs)
                },
            )
        }
        preferences.edit().putString(KEY_PROFILES, array.toString()).apply()
    }

    private fun loadProfiles(): List<TunnelProfile> {
        val raw = preferences.getString(KEY_PROFILES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        TunnelProfile(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            protocol = item.optString("protocol"),
                            host = item.optString("host"),
                            port = item.optInt("port"),
                            latencyMs = item.optInt("latencyMs", -1).takeIf { it >= 0 },
                            statusText = item.optString("statusText").ifBlank { "Not tested" },
                            autoConnect = item.optString("autoConnect").ifBlank { "Manual" },
                            configText = item.optString("configText").ifBlank { null },
                            lastCheckedAtEpochMs = item.optLong("lastCheckedAtEpochMs"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun readAssignments(): Map<String, String> {
        val raw = preferences.getString(KEY_ASSIGNMENTS, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { key -> put(key, json.optString(key)) }
            }
        }.getOrDefault(emptyMap())
    }

    companion object {
        private const val KEY_PROFILES = "tunnel_profiles_v1"
        private const val KEY_ACTIVE = "tunnel_active_id"
        private const val KEY_KILL_SWITCH = "tunnel_kill_switch"
        private const val KEY_ASSIGNMENTS = "tunnel_assignments_v1"
    }
}
