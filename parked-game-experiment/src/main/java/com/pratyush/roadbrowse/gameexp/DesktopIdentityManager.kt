package com.pratyush.roadbrowse.gameexp

import android.content.Context
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject

data class ChromiumVersionInfo(
    val packageName: String?,
    val fullVersion: String?,
    val majorVersion: String?
)

data class BrowserIdentityDiagnostics(
    val isDesktopMode: Boolean,
    val chromiumPackage: String?,
    val chromiumVersion: String?,
    val chromiumMajorVersion: String?,
    val appliedUserAgent: String,
    val userAgentMetadataSupported: Boolean,
    val metadataSummary: String
)

data class JsEnvironmentProbe(
    val userAgent: String = "N/A",
    val platform: String = "N/A",
    val uaDataPlatform: String = "Unavailable",
    val uaDataMobile: String = "Unavailable",
    val maxTouchPoints: String = "N/A",
    val viewportWidth: Int = 0,
    val viewportHeight: Int = 0,
    val screenWidth: Int = 0,
    val screenHeight: Int = 0,
    val probeError: String? = null
)

/**
 * Manages RoadBrowse's Desktop Browser Identity configuration (Windows 10/11 Chromium UA,
 * User-Agent Client Hints via AndroidX WebKit, desktop viewport settings, and persistence).
 */
class DesktopIdentityManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var defaultUserAgentMetadata: UserAgentMetadata? = null
    private var capturedDefaultMetadata = false

    fun isDesktopIdentityEnabled(): Boolean {
        return prefs.getBoolean(KEY_DESKTOP_IDENTITY_ENABLED, true)
    }

    fun setDesktopIdentityEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DESKTOP_IDENTITY_ENABLED, enabled).apply()
    }

    fun resolveChromiumVersionInfo(): ChromiumVersionInfo {
        val pkg = WebViewCompat.getCurrentWebViewPackage(context)
        val defaultUa = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull()
        val (full, major) = parseChromiumVersion(pkg?.versionName, defaultUa)
        return ChromiumVersionInfo(
            packageName = pkg?.packageName,
            fullVersion = full,
            majorVersion = major
        )
    }

    fun applyIdentity(webView: WebView, desktopEnabled: Boolean): BrowserIdentityDiagnostics {
        val settings = webView.settings
        val metadataSupported = WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)

        if (metadataSupported && !capturedDefaultMetadata) {
            defaultUserAgentMetadata = runCatching {
                WebSettingsCompat.getUserAgentMetadata(settings)
            }.getOrNull()
            capturedDefaultMetadata = true
        }

        // Desktop-compatible viewport & zoom settings (no arbitrary fixed page width).
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false

        val versionInfo = resolveChromiumVersionInfo()
        val metadataSummary: String

        if (desktopEnabled) {
            val desktopUa = buildDesktopUserAgent(
                fullVersion = versionInfo.fullVersion,
                majorVersion = versionInfo.majorVersion
            )
            settings.userAgentString = desktopUa

            if (metadataSupported) {
                val desktopMetadata = buildDesktopUserAgentMetadata(
                    fullVersion = versionInfo.fullVersion,
                    majorVersion = versionInfo.majorVersion
                )
                WebSettingsCompat.setUserAgentMetadata(settings, desktopMetadata)
                metadataSummary = formatMetadataSummary(desktopMetadata)
            } else {
                metadataSummary = "Unsupported by installed WebView (UA string fallback only)"
            }
        } else {
            // Passing null restores the WebView's system default User-Agent string.
            settings.userAgentString = null
            if (metadataSupported) {
                val restored = defaultUserAgentMetadata
                    ?: UserAgentMetadata.Builder().setMobile(true).build()
                WebSettingsCompat.setUserAgentMetadata(settings, restored)
                metadataSummary = formatMetadataSummary(restored)
            } else {
                metadataSummary = "Unsupported by installed WebView (system default UA)"
            }
        }

        return BrowserIdentityDiagnostics(
            isDesktopMode = desktopEnabled,
            chromiumPackage = versionInfo.packageName,
            chromiumVersion = versionInfo.fullVersion,
            chromiumMajorVersion = versionInfo.majorVersion,
            appliedUserAgent = settings.userAgentString,
            userAgentMetadataSupported = metadataSupported,
            metadataSummary = metadataSummary
        )
    }

    fun probeJsEnvironment(webView: WebView, onResult: (JsEnvironmentProbe) -> Unit) {
        val script = """
            (function() {
                try {
                    var uad = navigator.userAgentData;
                    return JSON.stringify({
                        ua: navigator.userAgent || "",
                        platform: navigator.platform || "",
                        uaDataPlatform: uad ? String(uad.platform) : "Unavailable",
                        uaDataMobile: uad ? String(uad.mobile) : "Unavailable",
                        maxTouchPoints: typeof navigator.maxTouchPoints === "number" ? String(navigator.maxTouchPoints) : "N/A",
                        vw: window.innerWidth || 0,
                        vh: window.innerHeight || 0,
                        sw: (window.screen && window.screen.width) ? window.screen.width : 0,
                        sh: (window.screen && window.screen.height) ? window.screen.height : 0
                    });
                } catch (e) {
                    return JSON.stringify({ error: String(e) });
                }
            })();
        """.trimIndent()

        webView.evaluateJavascript(script) { raw ->
            onResult(parseJsProbeResult(raw))
        }
    }

    companion object {
        private const val PREFS_NAME = "roadbrowse_browser_prefs"
        private const val KEY_DESKTOP_IDENTITY_ENABLED = "desktop_identity_enabled"

        private val VERSION_REGEX = Regex("""(\d+)(?:\.\d+){1,3}""")
        private val CHROME_UA_REGEX = Regex("""Chrome/(\d+(?:\.\d+){1,3})""")

        fun parseChromiumVersion(
            packageVersionName: String?,
            defaultUserAgent: String?
        ): Pair<String?, String?> {
            val fromPkg = packageVersionName?.trim()?.let { VERSION_REGEX.find(it)?.value }
            val fromUa = defaultUserAgent?.let { CHROME_UA_REGEX.find(it)?.groupValues?.getOrNull(1) }
            val fullVersion = fromPkg ?: fromUa
            val majorVersion = fullVersion?.substringBefore('.')?.takeIf { it.isNotEmpty() }
            return fullVersion to majorVersion
        }

        fun buildDesktopUserAgent(fullVersion: String?, majorVersion: String?): String {
            val chromeToken = when {
                !fullVersion.isNullOrBlank() -> "Chrome/$fullVersion"
                !majorVersion.isNullOrBlank() -> "Chrome/$majorVersion.0.0.0"
                else -> "Chrome"
            }
            return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) $chromeToken Safari/537.36"
        }

        fun buildDesktopUserAgentMetadata(
            fullVersion: String?,
            majorVersion: String?
        ): UserAgentMetadata {
            val builder = UserAgentMetadata.Builder()
                .setMobile(false)
                .setPlatform("Windows")
                .setPlatformVersion("15.0.0")
                .setArchitecture("x86")
                .setBitness(64)
                // Empty string clears the Android device model instead of falling back to system default.
                .setModel("")
                .setWow64(false)

            if (!majorVersion.isNullOrBlank()) {
                val effectiveFull = fullVersion?.takeIf { it.isNotBlank() } ?: "$majorVersion.0.0.0"
                builder.setFullVersion(effectiveFull)
                builder.setBrandVersionList(
                    listOf(
                        UserAgentMetadata.BrandVersion.Builder()
                            .setBrand("Chromium")
                            .setMajorVersion(majorVersion)
                            .setFullVersion(effectiveFull)
                            .build(),
                        UserAgentMetadata.BrandVersion.Builder()
                            .setBrand("Google Chrome")
                            .setMajorVersion(majorVersion)
                            .setFullVersion(effectiveFull)
                            .build(),
                        UserAgentMetadata.BrandVersion.Builder()
                            .setBrand("Not_A Brand")
                            .setMajorVersion("24")
                            .setFullVersion("24.0.0.0")
                            .build()
                    )
                )
            }

            return builder.build()
        }

        fun formatMetadataSummary(metadata: UserAgentMetadata): String {
            val brands = metadata.brandVersionList.joinToString(", ") {
                "${it.brand}/${it.majorVersion}"
            }.ifEmpty { "default" }
            val bitnessLabel = if (metadata.bitness == UserAgentMetadata.BITNESS_DEFAULT) {
                "default"
            } else {
                metadata.bitness.toString()
            }
            return "mobile=${metadata.isMobile}, platform=${metadata.platform ?: "default"} " +
                "(${metadata.platformVersion ?: "default"}), arch=${metadata.architecture ?: "default"}, " +
                "bitness=$bitnessLabel, model='${metadata.model ?: "default"}', brands=[$brands]"
        }

        fun parseJsProbeResult(rawResult: String?): JsEnvironmentProbe {
            if (rawResult.isNullOrBlank() || rawResult == "null") {
                return JsEnvironmentProbe(probeError = "No active page or JS result")
            }
            return try {
                // evaluateJavascript returns a JSON-encoded string literal, so unwrap if needed.
                val jsonText = if (rawResult.startsWith("\"") && rawResult.endsWith("\"")) {
                    JSONObject("{\"v\":$rawResult}").getString("v")
                } else {
                    rawResult
                }
                val obj = JSONObject(jsonText)
                if (obj.has("error")) {
                    JsEnvironmentProbe(probeError = obj.getString("error"))
                } else {
                    JsEnvironmentProbe(
                        userAgent = obj.optString("ua", "N/A"),
                        platform = obj.optString("platform", "N/A"),
                        uaDataPlatform = obj.optString("uaDataPlatform", "Unavailable"),
                        uaDataMobile = obj.optString("uaDataMobile", "Unavailable"),
                        maxTouchPoints = obj.optString("maxTouchPoints", "N/A"),
                        viewportWidth = obj.optInt("vw", 0),
                        viewportHeight = obj.optInt("vh", 0),
                        screenWidth = obj.optInt("sw", 0),
                        screenHeight = obj.optInt("sh", 0)
                    )
                }
            } catch (e: Exception) {
                JsEnvironmentProbe(probeError = e.message ?: "Failed to parse JS probe")
            }
        }
    }
}
