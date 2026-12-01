package com.pratyush.roadbrowse.gameexp

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Resolves user input to direct http/https URLs or Google Search queries.
 */
object UrlNavigator {
    private const val GOOGLE_SEARCH_BASE = "https://www.google.com/search?q="
    const val DEFAULT_HOME_URL = "https://www.google.com"

    fun resolveInput(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return DEFAULT_HOME_URL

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
            "$GOOGLE_SEARCH_BASE$encoded"
        }
    }

    fun isSupportedScheme(scheme: String?): Boolean {
        val normalized = scheme?.lowercase()
        return normalized == "http" || normalized == "https"
    }
}
