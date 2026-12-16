package com.astradeck.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import java.net.Inet4Address
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

internal object Http {
    const val USER_AGENT = "Astra/0.2 (Android)"

    fun getText(
        url: String,
        accept: String = "application/json",
        timeoutMs: Int = 30_000,
    ): String {
        val connection = open(url, "GET", accept, timeoutMs)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                val message = connection.errorStream?.bufferedReader()?.use { it.readText() }
                    ?.take(300)
                    ?.replace('\n', ' ')
                error("HTTP $code${message?.let { ": $it" } ?: ""}")
            }
            return connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    fun head(url: String, timeoutMs: Int = 20_000): HttpURLConnection {
        val connection = open(url, "HEAD", "*/*", timeoutMs)
        connection.requestMethod = "HEAD"
        return connection
    }

    fun open(
        url: String,
        method: String = "GET",
        accept: String = "*/*",
        timeoutMs: Int = 30_000,
    ): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.instanceFollowRedirects = true
        connection.connectTimeout = timeoutMs
        connection.readTimeout = timeoutMs
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.setRequestProperty("Accept", accept)
        connection.setRequestProperty("Accept-Encoding", "identity")
        return connection
    }

    fun contentLength(connection: HttpURLConnection): Long {
        val raw = connection.getHeaderField("Content-Length") ?: return -1L
        return raw.toLongOrNull() ?: -1L
    }

    fun headContentLength(url: String, timeoutMs: Int = 20_000): Long {
        val connection = head(url, timeoutMs)
        return try {
            if (connection.responseCode in 200..299) contentLength(connection) else -1L
        } finally {
            connection.disconnect()
        }
    }
}

internal fun Context.connectivityManager(): ConnectivityManager =
    getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

internal fun NetworkCapabilities.transportLabel(): String = when {
    hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
    hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
    hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
    hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
    hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> "Bluetooth"
    else -> "Other"
}

internal fun LinkProperties.privateIpv4(): String? =
    linkAddresses
        .firstOrNull { it.address is Inet4Address && !it.address.isLoopbackAddress }
        ?.address
        ?.hostAddress
