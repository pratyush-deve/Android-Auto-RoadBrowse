package com.pratyush.roadbrowse.browserexp

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Pure URL/search query resolver and scheme validator for the Phase 0.7 browser.
 */
object UrlNavigator {

    const val HOME_URL = "https://duckduckgo.com"
    private const val SEARCH_BASE = "https://duckduckgo.com/?q="

    /**
     * Converts user input into a safe http/https URL.
     * - Explicit http:// or https:// URLs are preserved.
     * - Domain-like inputs (no whitespace, contains a dot, or localhost) get https:// prepended.
     * - All other inputs are treated as search queries.
     * - Disallowed explicit schemes (e.g., file://, javascript:, content://) return null.
     */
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
}
