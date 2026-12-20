package com.astradeck.emulation

import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * App-private storage for embedded-core save states. Slot 0 is the automatic
 * resume point written when a session pauses or exits; slots 1-4 are the
 * manual timeline slots. Nothing here touches shared device storage.
 */
object SaveStateStore {
    const val AUTO_SLOT = 0
    const val SLOT_COUNT = 5
    const val MANUAL_SLOTS = 4

    private const val PREFS = "astradeck_savestates"

    private val _revision = MutableStateFlow(0)

    /**
     * Bumped after any state file or metadata change so UI surfaces can refresh
     * their resume indicators without polling the filesystem.
     */
    val revision: StateFlow<Int> = _revision.asStateFlow()

    data class Info(
        val slot: Int,
        val file: File,
        val savedAtMs: Long,
        val title: String,
        val coreId: String,
    ) {
        val sizeBytes: Long
            get() = file.length()
    }

    fun slotRange(): IntRange = 0 until SLOT_COUNT

    fun manualSlotRange(): IntRange = 1 until SLOT_COUNT

    fun slotFile(context: Context, gameId: String, slot: Int): File =
        File(stateDir(context), "${key(gameId)}.slot${slot.coerceIn(0, SLOT_COUNT - 1)}.state")

    fun stateDir(context: Context): File =
        File(context.filesDir, "savestates").apply { mkdirs() }

    fun hasSlot(context: Context, gameId: String, slot: Int = AUTO_SLOT): Boolean =
        slotFile(context, gameId, slot).let { it.isFile && it.length() > 0L }

    fun hasAny(context: Context, gameId: String): Boolean =
        slotRange().any { hasSlot(context, gameId, it) }

    fun savedAt(context: Context, gameId: String, slot: Int = AUTO_SLOT): Long =
        slotFile(context, gameId, slot).lastModified()

    fun record(context: Context, gameId: String, slot: Int, coreId: String, title: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prefix = entryKey(gameId, slot)
        prefs.edit()
            .putString("$prefix.core", coreId)
            .putString("$prefix.title", title)
            .putLong("$prefix.savedAt", System.currentTimeMillis())
            .commit()
        bumpRevision()
    }

    fun coreId(context: Context, gameId: String, slot: Int = AUTO_SLOT): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("${entryKey(gameId, slot)}.core", null)

    fun info(context: Context, gameId: String, slot: Int = AUTO_SLOT): Info? {
        val safeSlot = slot.coerceIn(0, SLOT_COUNT - 1)
        val file = slotFile(context, gameId, safeSlot)
        if (!file.isFile || file.length() <= 0L) return null
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prefix = entryKey(gameId, safeSlot)
        return Info(
            slot = safeSlot,
            file = file,
            savedAtMs = prefs.getLong("$prefix.savedAt", file.lastModified()),
            title = prefs.getString("$prefix.title", null).orEmpty(),
            coreId = prefs.getString("$prefix.core", null).orEmpty(),
        )
    }

    /** All slots in order, with null entries for empty slots. */
    fun slots(context: Context, gameId: String): List<Info?> =
        slotRange().map { info(context, gameId, it) }

    /** Most recently written state across automatic and manual slots. */
    fun latest(context: Context, gameId: String): Info? =
        slots(context, gameId).filterNotNull().maxByOrNull { it.savedAtMs }

    fun deleteSlot(context: Context, gameId: String, slot: Int = AUTO_SLOT) {
        val safeSlot = slot.coerceIn(0, SLOT_COUNT - 1)
        val file = slotFile(context, gameId, safeSlot)
        if (file.exists()) file.delete()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prefix = entryKey(gameId, safeSlot)
        prefs.edit()
            .remove("$prefix.core")
            .remove("$prefix.title")
            .remove("$prefix.savedAt")
            .apply()
        bumpRevision()
    }

    fun deleteGame(context: Context, gameId: String) {
        slotRange().forEach { deleteSlot(context, gameId, it) }
    }

    fun slotName(slot: Int): String =
        if (slot == AUTO_SLOT) "Auto resume" else "Slot $slot"

    /** Compact relative timestamp for indicators such as "2h ago". */
    fun relativeTime(savedAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val delta = (nowMs - savedAtMs).coerceAtLeast(0L)
        val minutes = delta / 60_000L
        return when {
            minutes < 1L -> "just now"
            minutes < 60L -> "${minutes}m ago"
            minutes < 24L * 60L -> "${minutes / 60L}h ago"
            minutes < 7L * 24L * 60L -> "${minutes / (24L * 60L)}d ago"
            else -> DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())
                .format(Date(savedAtMs))
        }
    }

    /** Full local timestamp for the timeline. */
    fun absoluteTime(savedAtMs: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault())
            .format(Date(savedAtMs))

    private fun bumpRevision() {
        _revision.update { it + 1 }
    }

    private fun entryKey(gameId: String, slot: Int): String = "${key(gameId)}.$slot"

    private fun key(gameId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(gameId.toByteArray(Charsets.UTF_8))
        val hex = buildString(digest.size * 2) {
            digest.forEach { byte ->
                val value = byte.toInt() and 0xFF
                append("0123456789abcdef"[value ushr 4])
                append("0123456789abcdef"[value and 0x0F])
            }
        }
        return hex.take(24)
    }
}
