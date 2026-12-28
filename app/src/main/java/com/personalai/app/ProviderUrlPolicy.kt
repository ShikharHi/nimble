package com.personalai.app

import java.net.InetAddress
import java.net.URI
import java.util.Locale

/** Cleartext HTTP is restricted to explicit local names or private literal IPs. */
object ProviderUrlPolicy {
    @JvmStatic fun validate(baseUrl: String?) {
        require(!baseUrl.isNullOrBlank()) { "Enter an API base URL." }
        val uri = try { URI(baseUrl.trim()) } catch (_: Exception) {
            throw IllegalArgumentException("Enter a valid API URL.")
        }
        val scheme = uri.scheme
        val host = uri.host
        require(scheme != null && host != null && uri.rawUserInfo == null) {
            "Enter a valid API URL without embedded credentials."
        }
        if (scheme.equals("https", true)) return
        require(scheme.equals("http", true)) {
            "The API URL must use HTTPS, or HTTP for a local provider."
        }
        require(isLocalHost(host)) {
            "Unencrypted HTTP is allowed only for local providers. Use HTTPS for online providers."
        }
    }

    @JvmStatic fun isLocalHost(rawHost: String?): Boolean {
        if (rawHost.isNullOrEmpty()) return false
        var host = rawHost.lowercase(Locale.ROOT)
        if (host.startsWith("[") && host.endsWith("]")) host = host.substring(1, host.length - 1)
        while (host.endsWith(".")) host = host.dropLast(1)
        if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return true
        if (host.contains(':')) {
            return try {
                val address = InetAddress.getByName(host).address
                if (address.size != 16) false else {
                    val loopback = address.take(15).all { it == 0.toByte() } && address[15] == 1.toByte()
                    val uniqueLocal = (address[0].toInt() and 0xfe) == 0xfc
                    val linkLocal = (address[0].toInt() and 0xff) == 0xfe &&
                        (address[1].toInt() and 0xc0) == 0x80
                    loopback || uniqueLocal || linkLocal
                }
            } catch (_: Exception) { false }
        }
        val parts = host.split(".")
        if (parts.size != 4) return false
        val octets = parts.map { part ->
            if (part.isEmpty() || (part.length > 1 && part[0] == '+')) return false
            part.toIntOrNull()?.takeIf { it in 0..255 } ?: return false
        }
        val a = octets[0]; val b = octets[1]
        return a == 10 || a == 127 || (a == 172 && b in 16..31) ||
            (a == 192 && b == 168) || (a == 169 && b == 254)
    }
}
