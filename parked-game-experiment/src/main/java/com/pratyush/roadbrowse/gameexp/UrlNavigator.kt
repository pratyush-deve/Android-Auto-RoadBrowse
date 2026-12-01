package com.pratyush.roadbrowse.gameexp

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object UrlNavigator {
    const val HOME_URL = "https://duckduckgo.com"
    const val HOME_SENTINEL = "roadbrowse://home"
    private const val SEARCH_BASE = "https://duckduckgo.com/?q="

    fun resolveInput(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return HOME_URL

        val schemeMatch = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):").find(trimmed)
        if (schemeMatch != null) {
            val scheme = schemeMatch.groupValues[1].lowercase()
            return if (scheme == "http" || scheme == "https") trimmed else null
        }

        val hasWhitespace = trimmed.any { it.isWhitespace() }
        val looksLikeDomain = !hasWhitespace &&
            (trimmed.contains('.') || trimmed.startsWith("localhost", ignoreCase = true))

        return if (looksLikeDomain) {
            "https://$trimmed"
        } else {
            val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
            "$SEARCH_BASE$encoded"
        }
    }

    fun isSupportedScheme(scheme: String?): Boolean {
        val normalized = scheme?.lowercase()
        return normalized == "http" || normalized == "https"
    }

    fun isHttps(url: String?): Boolean = url?.trim()?.lowercase()?.startsWith("https://") == true

    fun extractTitleOrHost(url: String): String {
        return try {
            val host = URI(url).host
            if (!host.isNullOrBlank()) host.removePrefix("www.") else url
        } catch (_: Throwable) {
            url
        }
    }
}
