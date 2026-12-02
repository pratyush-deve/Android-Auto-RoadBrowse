package com.pratyush.roadbrowse.gameexp

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaDrm
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import java.util.UUID

data class DeviceEnvironmentInfo(
    val manufacturer: String,
    val model: String,
    val product: String,
    val device: String,
    val androidVersion: String,
    val apiLevel: Int,
    val displayId: Int,
    val displayName: String,
    val displayResolution: String,
    val executionEnvironment: String,
    val entryPointLabel: String
)

data class NativeDrmDiagnostics(
    val widevineSupported: Boolean,
    val mp4SchemeSupported: Boolean,
    val securityLevel: String,
    val maxSecurityLevel: String,
    val maxSessionCount: String,
    val vendor: String,
    val version: String,
    val description: String,
    val algorithms: String,
    val hdcpLevel: String,
    val maxHdcpLevel: String,
    val systemId: String,
    val error: String? = null
)

data class NativeCodecSupport(
    val label: String,
    val mimeType: String,
    val decoderAvailable: Boolean,
    val hardwareAccelerated: Boolean,
    val secureDecoderAvailable: Boolean,
    val regularDecoders: List<String> = emptyList(),
    val secureDecoders: List<String> = emptyList()
)

data class WebViewConfigAudit(
    val androidVersion: String,
    val apiLevel: Int,
    val deviceModel: String,
    val hardwareAccelerated: Boolean,
    val javaScriptEnabled: Boolean,
    val domStorageEnabled: Boolean,
    val databaseEnabled: Boolean,
    val mediaPlaybackRequiresUserGesture: Boolean,
    val mixedContentMode: String,
    val acceptCookies: Boolean,
    val acceptThirdPartyCookies: Boolean,
    val userAgentMetadataSupported: Boolean,
    val multiProfileSupported: Boolean,
    val safeBrowsingSupported: Boolean,
    val muteAudioSupported: Boolean
)

data class JsCodecProbeResult(
    val label: String,
    val mimeType: String,
    val mseSupported: Boolean,
    val mcSupported: Boolean,
    val smooth: Boolean,
    val powerEfficient: Boolean
)

data class RobustnessProbeResult(
    val level: String,
    val granted: Boolean,
    val error: String? = null
)

data class JsMediaDiagnostics(
    val isSecureContext: Boolean = false,
    val emeAvailable: Boolean = false,
    val mediaCapabilitiesAvailable: Boolean = false,
    val mediaDevicesAvailable: Boolean = false,
    val widevineKeySystemAvailable: Boolean = false,
    val widevineAccessGranted: Boolean = false,
    val widevineError: String? = null,
    val supportedVideoCapabilities: List<String> = emptyList(),
    val supportedAudioCapabilities: List<String> = emptyList(),
    val supportedRobustnessLevels: List<String> = emptyList(),
    val robustnessResults: List<RobustnessProbeResult> = emptyList(),
    val codecs: List<JsCodecProbeResult> = emptyList(),
    val probeError: String? = null
)

/**
 * Collects native Android MediaDrm (Widevine), MediaCodec hardware/secure decoder capabilities,
 * WebView configuration audit, and parses async JavaScript EME/MediaCapabilities probes.
 */
object MediaDiagnosticsManager {

    val WIDEVINE_UUID: UUID = UUID.fromString("edef8ba9-79d6-4ace-a3c8-27dcd51d21ed")

    private val CODEC_TARGETS = listOf(
        "H.264 / AVC" to "video/avc",
        "VP9" to "video/x-vnd.on2.vp9",
        "AV1" to "video/av01",
        "HEVC" to "video/hevc",
        "AAC" to "audio/mp4a-latm",
        "Opus" to "audio/opus"
    )

    fun collectDeviceEnvironment(
        context: Context,
        displayId: Int,
        entryPointLabel: String
    ): DeviceEnvironmentInfo {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(displayId) ?: dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val displayName = display?.name ?: "Unknown"
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        display?.getRealMetrics(metrics)
        val resolution = if (metrics.widthPixels > 0 && metrics.heightPixels > 0) {
            "${metrics.widthPixels}x${metrics.heightPixels} (${metrics.densityDpi}dpi)"
        } else {
            "Unknown"
        }
        val executionEnv = when {
            displayId != Display.DEFAULT_DISPLAY ->
                "Projected / Secondary Display (DHU or Android Auto displayId=$displayId — NOT native head unit)"
            Build.MODEL.contains("CPH", ignoreCase = true) || Build.MANUFACTURER.equals("OPPO", ignoreCase = true) ->
                "Phone / Handheld Test Device (${Build.MANUFACTURER} ${Build.MODEL} — NOT MG Windsor infotainment)"
            else ->
                "Primary Display (${Build.MANUFACTURER} ${Build.MODEL} — verify target hardware)"
        }
        return DeviceEnvironmentInfo(
            manufacturer = Build.MANUFACTURER ?: "Unknown",
            model = Build.MODEL ?: "Unknown",
            product = Build.PRODUCT ?: "Unknown",
            device = Build.DEVICE ?: "Unknown",
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            apiLevel = Build.VERSION.SDK_INT,
            displayId = displayId,
            displayName = displayName,
            displayResolution = resolution,
            executionEnvironment = executionEnv,
            entryPointLabel = entryPointLabel
        )
    }

    fun probeNativeWidevineDrm(): NativeDrmDiagnostics {
        val supported = runCatching { MediaDrm.isCryptoSchemeSupported(WIDEVINE_UUID) }.getOrDefault(false)
        val mp4Supported = runCatching { MediaDrm.isCryptoSchemeSupported(WIDEVINE_UUID, "video/mp4") }.getOrDefault(false)
        if (!supported) {
            return NativeDrmDiagnostics(
                widevineSupported = false,
                mp4SchemeSupported = false,
                securityLevel = "Unavailable",
                maxSecurityLevel = "Unavailable",
                maxSessionCount = "N/A",
                vendor = "N/A",
                version = "N/A",
                description = "N/A",
                algorithms = "N/A",
                hdcpLevel = "N/A",
                maxHdcpLevel = "N/A",
                systemId = "N/A",
                error = "Widevine UUID is not supported on this device."
            )
        }

        var drm: MediaDrm? = null
        return try {
            drm = MediaDrm(WIDEVINE_UUID)
            val maxSecLevel = safeDrmProperty(drm, "maxSecurityLevel")
            val maxSessions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { drm.maxSessionCount.toString() }.getOrDefault("Unavailable")
            } else {
                "API<28"
            }
            NativeDrmDiagnostics(
                widevineSupported = true,
                mp4SchemeSupported = mp4Supported,
                securityLevel = safeDrmProperty(drm, "securityLevel"),
                maxSecurityLevel = maxSecLevel,
                maxSessionCount = maxSessions,
                vendor = safeDrmProperty(drm, MediaDrm.PROPERTY_VENDOR),
                version = safeDrmProperty(drm, MediaDrm.PROPERTY_VERSION),
                description = safeDrmProperty(drm, MediaDrm.PROPERTY_DESCRIPTION),
                algorithms = safeDrmProperty(drm, MediaDrm.PROPERTY_ALGORITHMS),
                hdcpLevel = safeDrmProperty(drm, "hdcpLevel"),
                maxHdcpLevel = safeDrmProperty(drm, "maxHdcpLevel"),
                systemId = safeDrmProperty(drm, "systemId")
            )
        } catch (e: Exception) {
            NativeDrmDiagnostics(
                widevineSupported = true,
                mp4SchemeSupported = mp4Supported,
                securityLevel = "Unknown",
                maxSecurityLevel = "Unknown",
                maxSessionCount = "Unknown",
                vendor = "Unknown",
                version = "Unknown",
                description = "Unknown",
                algorithms = "Unknown",
                hdcpLevel = "Unknown",
                maxHdcpLevel = "Unknown",
                systemId = "Unknown",
                error = e.message ?: "Failed to query MediaDrm properties"
            )
        } finally {
            if (drm != null) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        drm.close()
                    } else {
                        @Suppress("DEPRECATION")
                        drm.release()
                    }
                }
            }
        }
    }

    private fun safeDrmProperty(drm: MediaDrm, key: String): String {
        return runCatching {
            drm.getPropertyString(key).takeIf { it.isNotBlank() } ?: "Unavailable"
        }.getOrDefault("Unavailable")
    }

    fun probeNativeCodecs(): List<NativeCodecSupport> {
        // ALL_CODECS is required on Android to include .secure hardware decoders.
        val codecInfos = runCatching {
            MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.filter { !it.isEncoder }
        }.getOrDefault(emptyList())

        return CODEC_TARGETS.map { (label, mime) ->
            val matching = codecInfos.filter { info ->
                info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
            }
            val secureInfos = matching.filter { info ->
                val hasSecureFeature = runCatching {
                    info.getCapabilitiesForType(mime)
                        .isFeatureSupported(MediaCodecInfo.CodecCapabilities.FEATURE_SecurePlayback)
                }.getOrDefault(false)
                hasSecureFeature || info.name.endsWith(".secure", ignoreCase = true)
            }
            val regularInfos = matching.filterNot { it in secureInfos }
            val hwAccel = matching.any { isHardwareDecoder(it) }
            NativeCodecSupport(
                label = label,
                mimeType = mime,
                decoderAvailable = matching.isNotEmpty(),
                hardwareAccelerated = hwAccel,
                secureDecoderAvailable = secureInfos.isNotEmpty(),
                regularDecoders = regularInfos.map { it.name }.distinct(),
                secureDecoders = secureInfos.map { it.name }.distinct()
            )
        }
    }

    private fun isHardwareDecoder(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return info.isHardwareAccelerated
        }
        val lower = info.name.lowercase()
        return !lower.startsWith("omx.google.") && !lower.startsWith("c2.android.")
    }

    fun auditWebViewConfig(webView: WebView): WebViewConfigAudit {
        val settings = webView.settings
        val cookieManager = CookieManager.getInstance()
        val mixedLabel = when (settings.mixedContentMode) {
            WebSettings.MIXED_CONTENT_NEVER_ALLOW -> "NEVER_ALLOW"
            WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE -> "COMPATIBILITY_MODE"
            WebSettings.MIXED_CONTENT_ALWAYS_ALLOW -> "ALWAYS_ALLOW"
            else -> settings.mixedContentMode.toString()
        }
        return WebViewConfigAudit(
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            apiLevel = Build.VERSION.SDK_INT,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            hardwareAccelerated = webView.isHardwareAccelerated,
            javaScriptEnabled = settings.javaScriptEnabled,
            domStorageEnabled = settings.domStorageEnabled,
            databaseEnabled = settings.databaseEnabled,
            mediaPlaybackRequiresUserGesture = settings.mediaPlaybackRequiresUserGesture,
            mixedContentMode = mixedLabel,
            acceptCookies = cookieManager.acceptCookie(),
            acceptThirdPartyCookies = cookieManager.acceptThirdPartyCookies(webView),
            userAgentMetadataSupported = WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA),
            multiProfileSupported = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE),
            safeBrowsingSupported = WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE),
            muteAudioSupported = WebViewFeature.isFeatureSupported(WebViewFeature.MUTE_AUDIO)
        )
    }

    fun buildJsMediaProbeScript(bridgeName: String): String {
        return """
            (async function() {
                var result = {
                    isSecureContext: !!window.isSecureContext,
                    emeAvailable: typeof navigator.requestMediaKeySystemAccess === "function",
                    mediaCapabilitiesAvailable: !!(navigator.mediaCapabilities && typeof navigator.mediaCapabilities.decodingInfo === "function"),
                    mediaDevicesAvailable: !!navigator.mediaDevices,
                    widevineKeySystemAvailable: false,
                    widevineAccessGranted: false,
                    widevineError: null,
                    supportedVideoCapabilities: [],
                    supportedAudioCapabilities: [],
                    supportedRobustnessLevels: [],
                    robustnessResults: [],
                    codecs: []
                };
                try {
                    if (result.emeAvailable) {
                        var robustnessCandidates = ["HW_SECURE_ALL", "HW_SECURE_DECODE", "HW_SECURE_CRYPTO", "SW_SECURE_DECODE", "SW_SECURE_CRYPTO", ""];
                        var videoCandidates = [
                            'video/mp4; codecs="avc1.42E01E"',
                            'video/webm; codecs="vp09.00.10.08"',
                            'video/mp4; codecs="hvc1.1.6.L93.B0"',
                            'video/mp4; codecs="av01.0.04M.08"'
                        ];
                        var audioCandidates = [
                            'audio/mp4; codecs="mp4a.40.2"',
                            'audio/webm; codecs="opus"'
                        ];
                        // Audio typically uses SW_SECURE_CRYPTO or default robustness even when video uses HW_SECURE_*.
                        var aCaps = audioCandidates.map(function(c) { return { contentType: c, robustness: "SW_SECURE_CRYPTO" }; });
                        var grantedConfig = null;
                        for (var r = 0; r < robustnessCandidates.length; r++) {
                            var rob = robustnessCandidates[r];
                            var label = rob || "default";
                            var vCaps = videoCandidates.map(function(c) { return rob ? { contentType: c, robustness: rob } : { contentType: c }; });
                            try {
                                var access = await navigator.requestMediaKeySystemAccess("com.widevine.alpha", [{
                                    initDataTypes: ["cenc", "webm"],
                                    videoCapabilities: vCaps,
                                    audioCapabilities: aCaps,
                                    distinctiveIdentifier: "optional",
                                    persistentState: "optional"
                                }]);
                                result.widevineKeySystemAvailable = true;
                                result.widevineAccessGranted = true;
                                result.supportedRobustnessLevels.push(label);
                                result.robustnessResults.push({ level: label, granted: true, error: null });
                                if (!grantedConfig) grantedConfig = access.getConfiguration();
                            } catch (e) {
                                var errText = (e && e.name ? e.name + ": " : "") + (e && e.message ? e.message : String(e));
                                result.robustnessResults.push({ level: label, granted: false, error: errText });
                                if (!result.widevineError) {
                                    result.widevineError = errText;
                                }
                            }
                        }
                        if (grantedConfig) {
                            result.widevineError = null;
                            if (grantedConfig.videoCapabilities) {
                                result.supportedVideoCapabilities = grantedConfig.videoCapabilities.map(function(v) {
                                    return v.contentType + (v.robustness ? " [" + v.robustness + "]" : "");
                                });
                            }
                            if (grantedConfig.audioCapabilities) {
                                result.supportedAudioCapabilities = grantedConfig.audioCapabilities.map(function(a) {
                                    return a.contentType + (a.robustness ? " [" + a.robustness + "]" : "");
                                });
                            }
                        }
                    }

                    var codecTests = [
                        { label: "H.264 / AVC", mime: 'video/mp4; codecs="avc1.42E01E"', video: true },
                        { label: "VP9", mime: 'video/webm; codecs="vp09.00.10.08"', video: true },
                        { label: "AV1", mime: 'video/mp4; codecs="av01.0.04M.08"', video: true },
                        { label: "HEVC", mime: 'video/mp4; codecs="hvc1.1.6.L93.B0"', video: true },
                        { label: "AAC", mime: 'audio/mp4; codecs="mp4a.40.2"', video: false },
                        { label: "Opus", mime: 'audio/webm; codecs="opus"', video: false }
                    ];
                    for (var i = 0; i < codecTests.length; i++) {
                        var t = codecTests[i];
                        var mse = typeof MediaSource !== "undefined" && typeof MediaSource.isTypeSupported === "function"
                            ? MediaSource.isTypeSupported(t.mime)
                            : false;
                        var mcSupported = false, smooth = false, powerEfficient = false;
                        if (result.mediaCapabilitiesAvailable) {
                            try {
                                var mcConfig = t.video
                                    ? { type: "media-source", video: { contentType: t.mime, width: 1280, height: 720, bitrate: 2500000, framerate: 30 } }
                                    : { type: "media-source", audio: { contentType: t.mime, channels: "2", bitrate: 128000, samplerate: 48000 } };
                                var info = await navigator.mediaCapabilities.decodingInfo(mcConfig);
                                mcSupported = !!info.supported;
                                smooth = !!info.smooth;
                                powerEfficient = !!info.powerEfficient;
                            } catch (_) {}
                        }
                        result.codecs.push({
                            label: t.label,
                            mime: t.mime,
                            mseSupported: mse,
                            mcSupported: mcSupported,
                            smooth: smooth,
                            powerEfficient: powerEfficient
                        });
                    }
                } catch (err) {
                    result.probeError = String(err);
                }
                if (window.$bridgeName && typeof window.$bridgeName.onMediaProbeResult === "function") {
                    window.$bridgeName.onMediaProbeResult(JSON.stringify(result));
                }
            })();
        """.trimIndent()
    }

    fun parseJsMediaProbe(jsonText: String?): JsMediaDiagnostics {
        if (jsonText.isNullOrBlank()) {
            return JsMediaDiagnostics(probeError = "Empty media probe result")
        }
        return try {
            val obj = JSONObject(jsonText)
            val videoCaps = mutableListOf<String>()
            obj.optJSONArray("supportedVideoCapabilities")?.let { arr ->
                for (i in 0 until arr.length()) videoCaps.add(arr.getString(i))
            }
            val audioCaps = mutableListOf<String>()
            obj.optJSONArray("supportedAudioCapabilities")?.let { arr ->
                for (i in 0 until arr.length()) audioCaps.add(arr.getString(i))
            }
            val robustness = mutableListOf<String>()
            obj.optJSONArray("supportedRobustnessLevels")?.let { arr ->
                for (i in 0 until arr.length()) robustness.add(arr.getString(i))
            }
            val robustnessResults = mutableListOf<RobustnessProbeResult>()
            obj.optJSONArray("robustnessResults")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    robustnessResults.add(
                        RobustnessProbeResult(
                            level = item.optString("level"),
                            granted = item.optBoolean("granted"),
                            error = item.optString("error").takeIf { it.isNotBlank() && it != "null" }
                        )
                    )
                }
            }
            val codecs = mutableListOf<JsCodecProbeResult>()
            obj.optJSONArray("codecs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val c = arr.getJSONObject(i)
                    codecs.add(
                        JsCodecProbeResult(
                            label = c.optString("label"),
                            mimeType = c.optString("mime"),
                            mseSupported = c.optBoolean("mseSupported"),
                            mcSupported = c.optBoolean("mcSupported"),
                            smooth = c.optBoolean("smooth"),
                            powerEfficient = c.optBoolean("powerEfficient")
                        )
                    )
                }
            }
            JsMediaDiagnostics(
                isSecureContext = obj.optBoolean("isSecureContext"),
                emeAvailable = obj.optBoolean("emeAvailable"),
                mediaCapabilitiesAvailable = obj.optBoolean("mediaCapabilitiesAvailable"),
                mediaDevicesAvailable = obj.optBoolean("mediaDevicesAvailable"),
                widevineKeySystemAvailable = obj.optBoolean("widevineKeySystemAvailable"),
                widevineAccessGranted = obj.optBoolean("widevineAccessGranted"),
                widevineError = obj.optString("widevineError").takeIf { it.isNotBlank() && it != "null" },
                supportedVideoCapabilities = videoCaps,
                supportedAudioCapabilities = audioCaps,
                supportedRobustnessLevels = robustness,
                robustnessResults = robustnessResults,
                codecs = codecs,
                probeError = obj.optString("probeError").takeIf { it.isNotBlank() && it != "null" }
            )
        } catch (e: Exception) {
            JsMediaDiagnostics(probeError = e.message ?: "Failed to parse media probe")
        }
    }

    fun computeCompatibilityWarnings(
        identity: BrowserIdentityDiagnostics?,
        configAudit: WebViewConfigAudit?,
        nativeDrm: NativeDrmDiagnostics?,
        jsMedia: JsMediaDiagnostics?,
        recentIssues: List<String>
    ): List<String> {
        val warnings = mutableListOf<String>()
        if (identity?.userAgentMetadataSupported == false) {
            warnings.add("WebView does not support USER_AGENT_METADATA; Client Hints rely on UA string fallback.")
        }
        if (configAudit != null && !configAudit.hardwareAccelerated) {
            warnings.add("WebView is not hardware-accelerated; HD video playback may fail or drop frames.")
        }
        if (nativeDrm != null && !nativeDrm.widevineSupported) {
            warnings.add("Native Widevine MediaDrm is unavailable on this device; DRM-protected streams cannot play.")
        } else if (nativeDrm?.securityLevel?.equals("L3", ignoreCase = true) == true) {
            warnings.add("Widevine security level is L3 (software); services requiring L1/HDCP (e.g. Netflix/Prime HD) may restrict or block playback.")
        }
        if (jsMedia != null) {
            if (!jsMedia.isSecureContext) {
                warnings.add("Current page is not a Secure Context (HTTPS); EME is disabled by browser security policy.")
            } else if (!jsMedia.emeAvailable) {
                warnings.add("navigator.requestMediaKeySystemAccess (EME) is unavailable in this WebView.")
            } else if (!jsMedia.widevineAccessGranted) {
                warnings.add("Widevine key system access (com.widevine.alpha) was denied or unsupported: ${jsMedia.widevineError ?: "unknown error"}.")
            }
        }
        if (recentIssues.isNotEmpty()) {
            warnings.add("Recent console/HTTP errors captured (${recentIssues.size}); see log entries below.")
        }
        if (warnings.isEmpty()) {
            warnings.add("No critical WebView or DRM configuration issues detected locally. Note: server-side service policies (e.g. VMP / WebView BFF checks) may still restrict playback.")
        }
        return warnings
    }

    fun formatDiagnosticsReport(
        deviceEnv: DeviceEnvironmentInfo?,
        identity: BrowserIdentityDiagnostics?,
        jsProbe: JsEnvironmentProbe?,
        configAudit: WebViewConfigAudit?,
        nativeDrm: NativeDrmDiagnostics?,
        nativeCodecs: List<NativeCodecSupport>,
        jsMedia: JsMediaDiagnostics?,
        warnings: List<String>,
        recentIssues: List<String>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("=== RoadBrowse Diagnostics Report ===")
        sb.appendLine("[0. Device & Execution Environment]")
        sb.appendLine("Device: ${deviceEnv?.manufacturer ?: "?"} ${deviceEnv?.model ?: "?"} (product=${deviceEnv?.product ?: "?"}, device=${deviceEnv?.device ?: "?"})")
        sb.appendLine("OS: Android ${deviceEnv?.androidVersion ?: "?"} (API ${deviceEnv?.apiLevel ?: 0})")
        sb.appendLine("Display: id=${deviceEnv?.displayId ?: -1}, name=${deviceEnv?.displayName ?: "?"}, res=${deviceEnv?.displayResolution ?: "?"}")
        sb.appendLine("Environment: ${deviceEnv?.executionEnvironment ?: "Unknown"}")
        sb.appendLine("EntryPoint: ${deviceEnv?.entryPointLabel ?: "?"}")
        sb.appendLine()
        sb.appendLine("[1. Browser Identity]")
        sb.appendLine("Mode: ${if (identity?.isDesktopMode == true) "Desktop (Windows 10/11)" else "Mobile (Android Default)"}")
        sb.appendLine("Applied UA: ${identity?.appliedUserAgent ?: "N/A"}")
        sb.appendLine("JS navigator.userAgent: ${jsProbe?.userAgent ?: "N/A"}")
        sb.appendLine("JS navigator.platform: ${jsProbe?.platform ?: "N/A"}")
        sb.appendLine("JS maxTouchPoints: ${jsProbe?.maxTouchPoints ?: "N/A"}")
        sb.appendLine("JS Viewport / Screen: ${jsProbe?.viewportWidth ?: 0}x${jsProbe?.viewportHeight ?: 0} / ${jsProbe?.screenWidth ?: 0}x${jsProbe?.screenHeight ?: 0}")
        sb.appendLine()
        sb.appendLine("[2. Chromium / WebView]")
        sb.appendLine("WebView Package: ${identity?.chromiumPackage ?: "unknown"} (${identity?.chromiumVersion ?: "unknown"})")
        sb.appendLine("Config: js=${configAudit?.javaScriptEnabled}, domStorage=${configAudit?.domStorageEnabled}, db=${configAudit?.databaseEnabled}, hwAccel=${configAudit?.hardwareAccelerated}, mediaGestureRequired=${configAudit?.mediaPlaybackRequiresUserGesture}, mixedContent=${configAudit?.mixedContentMode}, cookies=${configAudit?.acceptCookies}, thirdPartyCookies=${configAudit?.acceptThirdPartyCookies}")
        sb.appendLine()
        sb.appendLine("[3. Client Hints]")
        sb.appendLine("USER_AGENT_METADATA supported: ${identity?.userAgentMetadataSupported}")
        sb.appendLine("Metadata: ${identity?.metadataSummary ?: "N/A"}")
        sb.appendLine("JS userAgentData.platform: ${jsProbe?.uaDataPlatform ?: "Unavailable"} | mobile: ${jsProbe?.uaDataMobile ?: "Unavailable"}")
        sb.appendLine()
        sb.appendLine("[4. EME / Widevine]")
        sb.appendLine("SecureContext: ${jsMedia?.isSecureContext} | EME: ${jsMedia?.emeAvailable} | MediaCapabilities: ${jsMedia?.mediaCapabilitiesAvailable} | MediaDevices: ${jsMedia?.mediaDevicesAvailable}")
        sb.appendLine("Widevine Available: ${jsMedia?.widevineKeySystemAvailable} | Access Granted: ${jsMedia?.widevineAccessGranted}")
        sb.appendLine("Supported Robustness: ${jsMedia?.supportedRobustnessLevels?.joinToString().orEmpty().ifEmpty { "None" }}")
        jsMedia?.robustnessResults?.forEach { r ->
            sb.appendLine("  - ${r.level}: ${if (r.granted) "GRANTED" else "REJECTED (${r.error ?: "unknown"})"}")
        }
        if (!jsMedia?.widevineError.isNullOrBlank()) sb.appendLine("Widevine Error: ${jsMedia?.widevineError}")
        sb.appendLine()
        sb.appendLine("[5. Native DRM (Widevine)]")
        sb.appendLine("Supported: ${nativeDrm?.widevineSupported} (mp4=${nativeDrm?.mp4SchemeSupported}) | Security Level: ${nativeDrm?.securityLevel} (max=${nativeDrm?.maxSecurityLevel}) | Sessions: ${nativeDrm?.maxSessionCount}")
        sb.appendLine("Vendor: ${nativeDrm?.vendor} | Version: ${nativeDrm?.version}")
        sb.appendLine("HDCP: ${nativeDrm?.hdcpLevel} (Max: ${nativeDrm?.maxHdcpLevel}) | SystemId: ${nativeDrm?.systemId}")
        sb.appendLine("Algorithms: ${nativeDrm?.algorithms}")
        sb.appendLine()
        sb.appendLine("[6. Video & Audio Codecs (Native MediaCodec ALL_CODECS)]")
        nativeCodecs.forEach { c ->
            sb.appendLine("${c.label} (${c.mimeType}): decoder=${c.decoderAvailable}, hw=${c.hardwareAccelerated}, secure=${c.secureDecoderAvailable} | normal=[${c.regularDecoders.joinToString()}] | secure=[${c.secureDecoders.joinToString()}]")
        }
        sb.appendLine()
        sb.appendLine("[7. Media Capabilities (JS MSE & decodingInfo)]")
        jsMedia?.codecs?.forEach { c ->
            sb.appendLine("${c.label}: mse=${c.mseSupported}, mcSupported=${c.mcSupported}, smooth=${c.smooth}, powerEfficient=${c.powerEfficient}")
        } ?: sb.appendLine("No active webpage probed.")
        sb.appendLine()
        sb.appendLine("[8. Compatibility Warnings & Recent Issues]")
        warnings.forEach { sb.appendLine("- $it") }
        recentIssues.forEach { sb.appendLine("  * $it") }
        return sb.toString()
    }
}
