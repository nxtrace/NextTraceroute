package com.surfaceocean.nexttraceroute

import inet.ipaddr.IPAddress
import inet.ipaddr.IPAddressString
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.IDN
import java.net.URI
import java.util.Locale

// Parse literals without DNS, zones, network prefixes or address ranges.
internal fun literalIp(text: String): IPAddress? {
    if (text.isEmpty() || text.length > 45) return null
    if (':' in text) {
        if (text.any { it !in "0123456789abcdefABCDEF:." }) return null
    } else {
        val parts = text.split('.')
        if (parts.size != 4 || parts.any {
                it.length !in 1..3 || (it.length > 1 && it[0] == '0') ||
                        it.any { c -> c !in '0'..'9' } || it.toInt() > 255
            }) return null
    }
    return IPAddressString(text).address
}

internal fun sameIp(left: String, right: String): Boolean {
    val address = literalIp(left) ?: return false
    return address == literalIp(right)
}

internal fun asciiDomain(text: String): String? {
    if (text.isBlank() || text.length > 1024) return null
    val name = try {
        IDN.toASCII(text, IDN.USE_STD3_ASCII_RULES).removeSuffix(".").lowercase(Locale.ROOT)
    } catch (_: IllegalArgumentException) {
        return null
    }
    return name.takeIf {
        it.length in 1..253 && it.substringAfterLast('.').any { c -> c in 'a'..'z' } &&
                it.split('.').all { label -> label.length in 1..63 }
    }
}

// Only the first authority is a target. URLs inside a query or fragment are data.
internal fun traceHost(input: String): String? {
    val value = input.trim()
    literalIp(value)?.let { return value }
    val authority = when {
        value.startsWith("//") -> value.drop(2)
        scheme.containsMatchIn(value) -> value.substringAfter("://")
        else -> value
    }.substringBefore('/').substringBefore('?').substringBefore('#')
    if (authority.isBlank() || '\\' in authority || authority.any { it.isWhitespace() }) return null
    val hostPort = authority.substringAfterLast('@')
    if (literalIp(hostPort) != null) return hostPort
    val bracketed = hostPort.startsWith('[')
    val host = if (bracketed) {
        val end = hostPort.indexOf(']')
        if (end < 0) return null
        hostPort.substring(1, end).takeIf { literalIp(it)?.isIPv6 == true } ?: return null
    } else hostPort.substringBefore(':')
    val suffix = hostPort.drop(host.length + if (bracketed) 2 else 0)
    if (suffix.isNotEmpty()) {
        if (!suffix.startsWith(':')) return null
        val port = suffix.drop(1)
        if (port.any { it !in '0'..'9' } || port.toIntOrNull() !in 1..65535) return null
    }
    return host.takeIf { literalIp(it) != null || asciiDomain(it) != null }
}

private val scheme = Regex("^[A-Za-z][A-Za-z0-9+.\\-]*://")

// Require an absolute URL before OkHttp can repair malformed input such as https:/host.
internal fun webEndpoint(value: String) = value.toHttpUrlOrNull()?.takeIf { url ->
    val uri = runCatching { URI(value) }.getOrNull()
    !uri?.rawAuthority.isNullOrEmpty() && uri.rawUserInfo == null &&
            (literalIp(url.host) != null || asciiDomain(url.host) != null)
}
