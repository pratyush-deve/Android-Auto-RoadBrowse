package com.pratyush.roadbrowse.gameexp

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.webkit.WebView

sealed class ExternalUriAction {
    data object AllowInWebView : ExternalUriAction()
    data class LoadFallbackUrl(val url: String) : ExternalUriAction()
    data class LaunchedExternalApp(val targetDescription: String) : ExternalUriAction()
    data class BlockedOrUnavailable(val message: String) : ExternalUriAction()
}

/**
 * Safely handles non-HTTP(S) navigation requests from WebViewClient.shouldOverrideUrlLoading:
 * - intent:// URIs (sanitized, validated, with browser_fallback_url support)
 * - market:// URIs (Play Store launch or HTTPS Play Store web fallback)
 * - Android app deep links (mailto:, tel:, primevideo://, nflx://, etc.)
 * - Blocks dangerous schemes (file:, javascript:, content:, data:, blob:)
 */
object ExternalUriHandler {

    private val BLOCKED_SCHEMES = setOf(
        "file",
        "javascript",
        "content",
        "data",
        "blob",
        "about"
    )

    private val ALLOWED_INTENT_DATA_SCHEMES = setOf(
        "http",
        "https",
        "market",
        "mailto",
        "tel"
    )

    fun handleUri(context: Context, webView: WebView?, uri: Uri): ExternalUriAction {
        val scheme = uri.scheme?.lowercase()
        if (scheme.isNullOrBlank()) {
            return ExternalUriAction.BlockedOrUnavailable("Blocked URI with missing scheme.")
        }

        if (UrlNavigator.isSupportedScheme(scheme)) {
            return ExternalUriAction.AllowInWebView
        }

        if (scheme in BLOCKED_SCHEMES) {
            return ExternalUriAction.BlockedOrUnavailable("Blocked unsafe URI scheme: $scheme")
        }

        return when (scheme) {
            "intent" -> handleIntentUri(context, webView, uri.toString())
            "market" -> handleMarketUri(context, webView, uri)
            else -> handleDeepLinkUri(context, uri, scheme)
        }
    }

    private fun handleIntentUri(
        context: Context,
        webView: WebView?,
        rawIntentUri: String
    ): ExternalUriAction {
        val parsedIntent = runCatching {
            Intent.parseUri(rawIntentUri, Intent.URI_INTENT_SCHEME)
        }.getOrNull() ?: return ExternalUriAction.BlockedOrUnavailable("Malformed intent URI.")

        // Sanitize untrusted intent fields per Android intent security guidelines.
        parsedIntent.addCategory(Intent.CATEGORY_BROWSABLE)
        parsedIntent.component = null
        parsedIntent.selector = null
        parsedIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val fallbackUrl = extractSafeFallbackUrl(parsedIntent.getStringExtra("browser_fallback_url"))

        val dataScheme = parsedIntent.data?.scheme?.lowercase()
        if (dataScheme != null && dataScheme in BLOCKED_SCHEMES) {
            return if (fallbackUrl != null) {
                webView?.loadUrl(fallbackUrl)
                ExternalUriAction.LoadFallbackUrl(fallbackUrl)
            } else {
                ExternalUriAction.BlockedOrUnavailable("Blocked unsafe intent data scheme: $dataScheme")
            }
        }

        val targetPkg = parsedIntent.`package`?.takeIf { isValidPackageName(it) }
        if (parsedIntent.`package` != null && targetPkg == null) {
            parsedIntent.setPackage(null)
        }

        val resolved = context.packageManager.resolveActivity(
            parsedIntent,
            PackageManager.MATCH_DEFAULT_ONLY
        )
        if (resolved != null) {
            val launched = runCatching {
                context.startActivity(parsedIntent)
            }.isSuccess
            if (launched) {
                return ExternalUriAction.LaunchedExternalApp(targetPkg ?: resolved.activityInfo.packageName)
            }
        }

        if (fallbackUrl != null) {
            webView?.loadUrl(fallbackUrl)
            return ExternalUriAction.LoadFallbackUrl(fallbackUrl)
        }

        // If the intent's own data URI is http/https and no app is installed, load it in WebView.
        val intentDataUrl = parsedIntent.dataString
        if (dataScheme != null && UrlNavigator.isSupportedScheme(dataScheme) && !intentDataUrl.isNullOrBlank()) {
            webView?.loadUrl(intentDataUrl)
            return ExternalUriAction.LoadFallbackUrl(intentDataUrl)
        }

        val label = targetPkg ?: "external app"
        return ExternalUriAction.BlockedOrUnavailable("External app not available ($label).")
    }

    private fun handleMarketUri(
        context: Context,
        webView: WebView?,
        uri: Uri
    ): ExternalUriAction {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val resolved = context.packageManager.resolveActivity(
            intent,
            PackageManager.MATCH_DEFAULT_ONLY
        )
        if (resolved != null) {
            val launched = runCatching { context.startActivity(intent) }.isSuccess
            if (launched) {
                return ExternalUriAction.LaunchedExternalApp("Play Store")
            }
        }

        val webFallback = marketUriToPlayWebUrl(uri)
        if (webFallback != null) {
            webView?.loadUrl(webFallback)
            return ExternalUriAction.LoadFallbackUrl(webFallback)
        }

        return ExternalUriAction.BlockedOrUnavailable("App store is not available on this device.")
    }

    private fun handleDeepLinkUri(
        context: Context,
        uri: Uri,
        scheme: String
    ): ExternalUriAction {
        if (!isValidDeepLinkScheme(scheme)) {
            return ExternalUriAction.BlockedOrUnavailable("Blocked unsupported URI scheme: $scheme")
        }

        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val resolved = context.packageManager.resolveActivity(
            intent,
            PackageManager.MATCH_DEFAULT_ONLY
        ) ?: return ExternalUriAction.BlockedOrUnavailable("No app installed to handle $scheme:// link.")

        return try {
            context.startActivity(intent)
            ExternalUriAction.LaunchedExternalApp(resolved.activityInfo.packageName)
        } catch (_: ActivityNotFoundException) {
            ExternalUriAction.BlockedOrUnavailable("No app installed to handle $scheme:// link.")
        } catch (_: SecurityException) {
            ExternalUriAction.BlockedOrUnavailable("Permission denied launching $scheme:// link.")
        }
    }

    fun extractSafeFallbackUrl(rawFallback: String?): String? {
        val trimmed = rawFallback?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val scheme = trimmed.substringBefore(':', "").lowercase()
        return if (UrlNavigator.isSupportedScheme(scheme)) trimmed else null
    }

    fun marketUriToPlayWebUrl(uri: Uri): String? {
        if (!uri.scheme.equals("market", ignoreCase = true)) return null
        val host = uri.host?.lowercase() ?: return null
        if (host == "details") {
            val pkgId = uri.getQueryParameter("id")?.trim()?.takeIf { isValidPackageName(it) } ?: return null
            return "https://play.google.com/store/apps/details?id=${Uri.encode(pkgId)}"
        }
        if (host == "search") {
            val query = uri.getQueryParameter("q")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return "https://play.google.com/store/search?q=${Uri.encode(query)}"
        }
        return null
    }

    fun isValidPackageName(pkg: String): Boolean {
        return PACKAGE_NAME_REGEX.matches(pkg)
    }

    fun isValidDeepLinkScheme(scheme: String): Boolean {
        val lower = scheme.lowercase()
        if (lower in BLOCKED_SCHEMES) return false
        return SCHEME_REGEX.matches(lower) || lower in ALLOWED_INTENT_DATA_SCHEMES
    }

    private val PACKAGE_NAME_REGEX = Regex("""^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$""")
    private val SCHEME_REGEX = Regex("""^[a-z][a-z0-9+.-]{1,31}$""")
}
