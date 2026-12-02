package com.pratyush.roadbrowse.gameexp

import org.json.JSONObject
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList

enum class HotstarResourceType {
    BFF,
    MANIFEST,
    SEGMENT,
    LICENSE,
    METADATA,
    CDN,
    OTHER
}

enum class HotstarErrorCausality {
    CAUSAL,
    SECONDARY,
    UNRELATED
}

enum class HotstarRecordOutcome {
    DISPATCHED_STATUS_UNKNOWN,
    HTTP_ERROR,
    NETWORK_ERROR,
    PERF_OBSERVED
}

enum class HotstarFailureClassification(val label: String) {
    BFF_INITIALIZATION_FAILURE("BFF initialization failure"),
    MANIFEST_HTTP_FAILURE("Manifest HTTP failure"),
    MANIFEST_PARSING_FAILURE("Manifest parsing failure"),
    MEDIA_SEGMENT_FAILURE("Media segment failure"),
    EME_INITIALIZATION_FAILURE("EME initialization failure"),
    WIDEVINE_LICENSE_FAILURE("Widevine license failure"),
    DECODER_INITIALIZATION_FAILURE("Decoder initialization failure"),
    UNKNOWN("Unknown (insufficient evidence)")
}

data class HotstarNetworkRecord(
    val timestampMs: Long,
    val method: String,
    val host: String,
    val sanitizedPath: String,
    val statusCode: Int?,
    val isForMainFrame: Boolean,
    val resourceType: HotstarResourceType,
    val outcome: HotstarRecordOutcome,
    val durationMs: Long? = null,
    val note: String? = null
)

data class HotstarJsEvent(
    val timestampMs: Long,
    val category: String,
    val message: String,
    val causality: HotstarErrorCausality
)

enum class TimelineStatus {
    OK,
    REQUESTED,
    NOT_OBSERVED,
    CDP_REQUIRED
}

data class HotstarShakaError(
    val timestampMs: Long,
    val code: Int?,
    val category: Int?,
    val severity: Int?,
    val message: String,
    val dataSummary: String? = null,
    val loggerCategory: String? = null
)

data class TimelineStep(
    val order: Int,
    val title: String,
    val status: TimelineStatus,
    val detail: String
)

/**
 * Isolated, read-only diagnostic tracker for JioHotstar playback failures.
 * Never stores cookies, authorization headers, query tokens, request bodies, or license payloads.
 */
class HotstarDiagnosticsTracker {

    private val networkRecords = CopyOnWriteArrayList<HotstarNetworkRecord>()
    private val jsEvents = CopyOnWriteArrayList<HotstarJsEvent>()
    private val shakaErrors = CopyOnWriteArrayList<HotstarShakaError>()

    @Volatile
    var requestedWithAllowListSupported: Boolean? = null
        private set

    @Volatile
    var requestedWithSuppressedForHotstar: Boolean = false
        private set

    fun updateRequestedWithStatus(supported: Boolean, suppressedForHotstar: Boolean) {
        requestedWithAllowListSupported = supported
        requestedWithSuppressedForHotstar = suppressedForHotstar
    }

    fun recordRequest(
        method: String,
        rawUrl: String,
        isForMainFrame: Boolean,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val (host, path) = sanitizeUrl(rawUrl)
        val type = classifyResource(host, path)
        if (type == HotstarResourceType.OTHER && !isForMainFrame) return

        addNetworkRecord(
            HotstarNetworkRecord(
                timestampMs = timestampMs,
                method = method.uppercase(),
                host = host,
                sanitizedPath = path,
                statusCode = null,
                isForMainFrame = isForMainFrame,
                resourceType = type,
                outcome = HotstarRecordOutcome.DISPATCHED_STATUS_UNKNOWN,
                note = "dispatched (response status not visible to shouldInterceptRequest)"
            )
        )
    }

    fun recordHttpError(
        method: String,
        rawUrl: String,
        statusCode: Int,
        isForMainFrame: Boolean,
        reasonPhrase: String? = null,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val (host, path) = sanitizeUrl(rawUrl)
        val type = classifyResource(host, path)
        addNetworkRecord(
            HotstarNetworkRecord(
                timestampMs = timestampMs,
                method = method.uppercase(),
                host = host,
                sanitizedPath = path,
                statusCode = statusCode,
                isForMainFrame = isForMainFrame,
                resourceType = type,
                outcome = HotstarRecordOutcome.HTTP_ERROR,
                note = reasonPhrase?.takeIf { it.isNotBlank() }
            )
        )
    }

    fun recordNetworkFailure(
        method: String,
        rawUrl: String,
        errorCode: Int,
        description: String?,
        isForMainFrame: Boolean,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val (host, path) = sanitizeUrl(rawUrl)
        val type = classifyResource(host, path)
        addNetworkRecord(
            HotstarNetworkRecord(
                timestampMs = timestampMs,
                method = method.uppercase(),
                host = host,
                sanitizedPath = path,
                statusCode = null,
                isForMainFrame = isForMainFrame,
                resourceType = type,
                outcome = HotstarRecordOutcome.NETWORK_ERROR,
                note = "net_error=$errorCode (${description ?: "unknown"})"
            )
        )
    }

    fun recordPerformanceTiming(
        rawUrl: String,
        initiatorType: String,
        responseStatus: Int?,
        durationMs: Long,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val (host, path) = sanitizeUrl(rawUrl)
        val type = classifyResource(host, path)
        if (type == HotstarResourceType.OTHER) return

        val statusOrOpaque = responseStatus?.takeIf { it > 0 }
        val note = buildString {
            append("perf(")
            append(initiatorType.ifBlank { "resource" })
            append(")")
            if (statusOrOpaque == null) append(" status=opaque/unavailable")
        }
        addNetworkRecord(
            HotstarNetworkRecord(
                timestampMs = timestampMs,
                method = "PERF",
                host = host,
                sanitizedPath = path,
                statusCode = statusOrOpaque,
                isForMainFrame = false,
                resourceType = type,
                outcome = HotstarRecordOutcome.PERF_OBSERVED,
                durationMs = durationMs,
                note = note
            )
        )
    }

    fun recordJsOrPlayerEvent(
        category: String,
        rawMessage: String,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val sanitized = rawMessage.trim().take(240)
        if (sanitized.isEmpty()) return
        val causality = classifyErrorCausality(sanitized)
        if (jsEvents.size >= MAX_JS_EVENTS) {
            jsEvents.removeAt(0)
        }
        jsEvents.add(
            HotstarJsEvent(
                timestampMs = timestampMs,
                category = category,
                message = sanitized,
                causality = causality
            )
        )

        // Extract structured Shaka error details from the full untruncated message.
        parseShakaErrorFromText(rawMessage, timestampMs)?.let { recordShakaError(it) }
    }

    fun recordShakaError(error: HotstarShakaError) {
        if (shakaErrors.size >= MAX_SHAKA_ERRORS) {
            shakaErrors.removeAt(0)
        }
        shakaErrors.add(error)
    }

    fun ingestPassiveBridgeEvent(jsonText: String?) {
        if (jsonText.isNullOrBlank()) return
        runCatching {
            val obj = JSONObject(jsonText)
            when (obj.optString("kind")) {
                "perf" -> {
                    val url = obj.optString("url")
                    if (url.isNotBlank()) {
                        recordPerformanceTiming(
                            rawUrl = url,
                            initiatorType = obj.optString("initiator", "resource"),
                            responseStatus = obj.optInt("status", 0).takeIf { it > 0 },
                            durationMs = obj.optLong("durationMs", 0L)
                        )
                    }
                }
                "video" -> {
                    val event = obj.optString("event")
                    val detail = obj.optString("detail")
                    if (event.isNotBlank()) {
                        recordJsOrPlayerEvent("video.$event", detail)
                    }
                }
                "shaka_error" -> {
                    recordShakaError(
                        HotstarShakaError(
                            timestampMs = System.currentTimeMillis(),
                            code = obj.optInt("code", -1).takeIf { it >= 0 },
                            category = obj.optInt("category", -1).takeIf { it >= 0 },
                            severity = obj.optInt("severity", -1).takeIf { it >= 0 },
                            message = obj.optString("message", "Shaka error").take(200),
                            dataSummary = obj.optString("data").takeIf { it.isNotBlank() && it != "null" }?.take(160)
                        )
                    )
                }
            }
        }
    }

    fun buildPlaybackTimeline(): List<TimelineStep> {
        val bffReq = networkRecords.firstOrNull { it.resourceType == HotstarResourceType.BFF }
        val bffOk = networkRecords.firstOrNull {
            it.resourceType == HotstarResourceType.BFF && it.statusCode in 200..299
        }
        val manifestReq = networkRecords.firstOrNull { it.resourceType == HotstarResourceType.MANIFEST }
        val manifestResp = networkRecords.firstOrNull {
            it.resourceType == HotstarResourceType.MANIFEST &&
                (it.outcome == HotstarRecordOutcome.HTTP_ERROR ||
                    it.outcome == HotstarRecordOutcome.NETWORK_ERROR ||
                    (it.outcome == HotstarRecordOutcome.PERF_OBSERVED && it.statusCode != null))
        }
        val manifestParseErr = shakaErrors.firstOrNull { it.category == 4 }
        val encryptedEv = jsEvents.firstOrNull { it.category == "video.encrypted" }
        val waitingForKeyEv = jsEvents.firstOrNull { it.category == "video.waitingforkey" }
        val licenseReq = networkRecords.firstOrNull { it.resourceType == HotstarResourceType.LICENSE }
        val licenseResp = networkRecords.firstOrNull {
            it.resourceType == HotstarResourceType.LICENSE &&
                (it.outcome == HotstarRecordOutcome.HTTP_ERROR ||
                    it.outcome == HotstarRecordOutcome.NETWORK_ERROR ||
                    (it.outcome == HotstarRecordOutcome.PERF_OBSERVED && it.statusCode != null))
        }
        val metadataEv = jsEvents.firstOrNull {
            it.category == "video.loadedmetadata" || it.category == "video.loadeddata"
        }
        val playingEv = jsEvents.firstOrNull { it.category == "video.playing" }
        val failureEv = jsEvents.firstOrNull {
            it.category == "video.error" ||
                it.message.contains("ERR_PB_1442", ignoreCase = true) ||
                it.message.contains("TimeoutError", ignoreCase = true)
        } ?: shakaErrors.firstOrNull()?.let {
            HotstarJsEvent(it.timestampMs, "shaka", "code=${it.code} ${it.message}", HotstarErrorCausality.CAUSAL)
        }

        return listOf(
            TimelineStep(
                1,
                "BFF start request",
                if (bffOk != null) TimelineStatus.OK else if (bffReq != null) TimelineStatus.REQUESTED else TimelineStatus.NOT_OBSERVED,
                bffReq?.let { "${it.method} ${it.host}${it.sanitizedPath}" } ?: "NOT OBSERVED"
            ),
            TimelineStep(
                2,
                "Playback configuration received",
                if (bffOk != null) TimelineStatus.OK else TimelineStatus.NOT_OBSERVED,
                bffOk?.let { "HTTP ${it.statusCode} (${it.durationMs ?: 0}ms)" } ?: "NOT OBSERVED"
            ),
            TimelineStep(
                3,
                "Manifest request",
                if (manifestReq != null) TimelineStatus.REQUESTED else TimelineStatus.NOT_OBSERVED,
                manifestReq?.let { "${it.method} ${it.host}${it.sanitizedPath} (initiated; response not visible to shouldInterceptRequest)" }
                    ?: "NOT OBSERVED"
            ),
            TimelineStep(
                4,
                "Manifest response",
                if (manifestResp != null) TimelineStatus.OK else TimelineStatus.NOT_OBSERVED,
                manifestResp?.let { formatOutcome(it) } ?: "NOT OBSERVED (no response evidence captured)"
            ),
            TimelineStep(
                5,
                "Manifest parsing",
                if (manifestParseErr != null || encryptedEv != null || metadataEv != null) TimelineStatus.OK else TimelineStatus.NOT_OBSERVED,
                when {
                    manifestParseErr != null -> "Parser error code=${manifestParseErr.code}: ${manifestParseErr.message}"
                    encryptedEv != null || metadataEv != null -> "Inferred completed (media/encrypted event reached)"
                    else -> "NOT OBSERVED"
                }
            ),
            TimelineStep(
                6,
                "Encrypted event",
                if (encryptedEv != null) TimelineStatus.OK else TimelineStatus.NOT_OBSERVED,
                encryptedEv?.message ?: "NOT OBSERVED"
            ),
            TimelineStep(
                7,
                "MediaKeys initialization",
                if (waitingForKeyEv != null) TimelineStatus.OK else TimelineStatus.CDP_REQUIRED,
                waitingForKeyEv?.message ?: "CDP_REQUIRED (cannot be passively observed without EME wrapping)"
            ),
            TimelineStep(
                8,
                "License request",
                if (licenseReq != null) TimelineStatus.REQUESTED else TimelineStatus.CDP_REQUIRED,
                licenseReq?.let { "${it.method} ${it.host}${it.sanitizedPath}" }
                    ?: "CDP_REQUIRED (unavailable to in-app passive instrumentation)"
            ),
            TimelineStep(
                9,
                "License response",
                if (licenseResp != null) TimelineStatus.OK else TimelineStatus.CDP_REQUIRED,
                licenseResp?.let { formatOutcome(it) }
                    ?: "CDP_REQUIRED (unavailable to in-app passive instrumentation)"
            ),
            TimelineStep(
                10,
                "Media metadata loaded",
                if (metadataEv != null) TimelineStatus.OK else TimelineStatus.NOT_OBSERVED,
                metadataEv?.let { "${it.category}: ${it.message}" } ?: "NOT OBSERVED"
            ),
            TimelineStep(
                11,
                "Playback started or failed",
                if (playingEv != null || failureEv != null) TimelineStatus.OK else TimelineStatus.NOT_OBSERVED,
                when {
                    playingEv != null -> "PLAYING (${playingEv.message})"
                    failureEv != null -> "FAILED (${failureEv.category}: ${failureEv.message})"
                    else -> "NOT OBSERVED"
                }
            )
        )
    }

    fun classifyFailure(): Pair<HotstarFailureClassification, String> {
        val bffFail = networkRecords.firstOrNull {
            it.resourceType == HotstarResourceType.BFF &&
                (it.outcome == HotstarRecordOutcome.HTTP_ERROR || it.outcome == HotstarRecordOutcome.NETWORK_ERROR)
        }
        if (bffFail != null) {
            return HotstarFailureClassification.BFF_INITIALIZATION_FAILURE to
                "BFF failed with ${formatOutcome(bffFail)}"
        }

        val manifestFail = networkRecords.firstOrNull {
            it.resourceType == HotstarResourceType.MANIFEST &&
                (it.outcome == HotstarRecordOutcome.HTTP_ERROR || it.outcome == HotstarRecordOutcome.NETWORK_ERROR)
        }
        if (manifestFail != null) {
            return HotstarFailureClassification.MANIFEST_HTTP_FAILURE to
                "Manifest failed with ${formatOutcome(manifestFail)}"
        }

        val licenseFail = networkRecords.firstOrNull {
            it.resourceType == HotstarResourceType.LICENSE &&
                (it.outcome == HotstarRecordOutcome.HTTP_ERROR || it.outcome == HotstarRecordOutcome.NETWORK_ERROR)
        }
        if (licenseFail != null) {
            return HotstarFailureClassification.WIDEVINE_LICENSE_FAILURE to
                "License request failed with ${formatOutcome(licenseFail)}"
        }

        val segmentFail = networkRecords.firstOrNull {
            it.resourceType == HotstarResourceType.SEGMENT &&
                (it.outcome == HotstarRecordOutcome.HTTP_ERROR || it.outcome == HotstarRecordOutcome.NETWORK_ERROR)
        }
        if (segmentFail != null) {
            return HotstarFailureClassification.MEDIA_SEGMENT_FAILURE to
                "Media segment failed with ${formatOutcome(segmentFail)}"
        }

        val shakaCat4 = shakaErrors.firstOrNull { it.category == 4 }
        if (shakaCat4 != null) {
            return HotstarFailureClassification.MANIFEST_PARSING_FAILURE to
                "Shaka manifest error code=${shakaCat4.code}: ${shakaCat4.message}"
        }

        val shakaCat6 = shakaErrors.firstOrNull { it.category == 6 }
        if (shakaCat6 != null) {
            return HotstarFailureClassification.EME_INITIALIZATION_FAILURE to
                "Shaka DRM/EME error code=${shakaCat6.code}: ${shakaCat6.message}"
        }

        val videoDecodeErr = jsEvents.firstOrNull {
            it.category == "video.error" && it.message.contains("code=3")
        }
        if (videoDecodeErr != null) {
            return HotstarFailureClassification.DECODER_INITIALIZATION_FAILURE to
                "HTMLMediaElement MEDIA_ERR_DECODE (${videoDecodeErr.message})"
        }

        return HotstarFailureClassification.UNKNOWN to
            "No definitive HTTP/DRM/decoder failure captured in-app; use chrome://inspect (CDP) to inspect cross-origin MPD/license responses."
    }

    fun getNetworkRecords(): List<HotstarNetworkRecord> = networkRecords.toList()
    fun getJsEvents(): List<HotstarJsEvent> = jsEvents.toList()
    fun getShakaErrors(): List<HotstarShakaError> = shakaErrors.toList()

    fun clear() {
        networkRecords.clear()
        jsEvents.clear()
        shakaErrors.clear()
    }

    fun formatSummary(): String {
        val sb = StringBuilder()
        sb.appendLine(
            "X-Requested-With AllowList: supported=${requestedWithAllowListSupported ?: "Unknown"}, " +
                "suppressedForHotstar=$requestedWithSuppressedForHotstar"
        )
        if (networkRecords.isEmpty() && jsEvents.isEmpty() && shakaErrors.isEmpty()) {
            sb.append("No Hotstar-specific events captured yet.")
            return sb.toString()
        }
        val (classification, reason) = classifyFailure()
        sb.appendLine("Classification: ${classification.label} — $reason")
        sb.appendLine("Playback Timeline (NOT_OBSERVED/CDP_REQUIRED does not prove event never occurred):")
        buildPlaybackTimeline().forEach { step ->
            sb.appendLine("  ${step.order}. ${step.title} [${step.status}]: ${step.detail}")
        }
        if (shakaErrors.isNotEmpty()) {
            sb.appendLine("Shaka Errors:")
            shakaErrors.forEach { s ->
                val loggerPart = s.loggerCategory?.let { " loggerCat=$it" } ?: ""
                sb.appendLine("  code=${s.code ?: "?"} shakaCat=${s.category ?: "?"} sev=${s.severity ?: "?"}$loggerPart msg=${s.message}${s.dataSummary?.let { " data=$it" } ?: ""}")
            }
        }
        if (jsEvents.isNotEmpty()) {
            sb.appendLine("JS / Video Events:")
            jsEvents.forEach { e ->
                sb.appendLine("  [${e.causality}] (${e.category}) ${e.message}")
            }
        }
        if (networkRecords.isNotEmpty()) {
            sb.appendLine("Network / Resource Trace (sanitized):")
            networkRecords.forEach { r ->
                sb.appendLine("  [${r.resourceType}] ${r.method} ${r.host}${r.sanitizedPath} -> ${formatOutcome(r)} (main=${r.isForMainFrame})")
            }
        }
        return sb.toString().trimEnd()
    }

    private fun formatOutcome(r: HotstarNetworkRecord): String {
        return when (r.outcome) {
            HotstarRecordOutcome.HTTP_ERROR -> "HTTP ${r.statusCode} (${r.note ?: "error"})"
            HotstarRecordOutcome.NETWORK_ERROR -> r.note ?: "NETWORK_ERROR"
            HotstarRecordOutcome.PERF_OBSERVED -> {
                val st = r.statusCode?.let { "HTTP $it" } ?: "status=opaque"
                "$st in ${r.durationMs ?: 0}ms (${r.note ?: "perf"})"
            }
            HotstarRecordOutcome.DISPATCHED_STATUS_UNKNOWN -> "DISPATCHED (status=unknown)"
        }
    }

    private fun addNetworkRecord(record: HotstarNetworkRecord) {
        if (networkRecords.size >= MAX_NETWORK_RECORDS) {
            networkRecords.removeAt(0)
        }
        networkRecords.add(record)
    }

    companion object {
        private const val MAX_NETWORK_RECORDS = 60
        private const val MAX_JS_EVENTS = 40
        private const val MAX_SHAKA_ERRORS = 15

        private val SHAKA_CODE_REGEX = Regex("""["']?\bcode["']?\s*[:=]\s*(\d{3,5})\b""", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
        private val SHAKA_NUMERIC_CAT_REGEX = Regex("""["']?\bcategory["']?\s*[:=]\s*(\d+)\b""", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
        private val LOGGER_STR_CAT_REGEX = Regex("""["']?\bcategory["']?\s*[:=]\s*["']([a-zA-Z0-9_-]+)["']""", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
        private val SHAKA_SEV_REGEX = Regex("""["']?\bseverity["']?\s*[:=]\s*(\d+)\b""", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
        private val SHAKA_DATA_REGEX = Regex("""["']?\bdata["']?\s*[:=]\s*\[(.*?)\]""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

        fun parseShakaErrorFromText(text: String, timestampMs: Long = System.currentTimeMillis()): HotstarShakaError? {
            val lower = text.lowercase()
            if (!lower.contains("shaka") && !lower.contains("7000") && SHAKA_CODE_REGEX.find(text) == null) return null
            val code = SHAKA_CODE_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: if (lower.contains("7000")) 7000 else null
            // Only numeric category is a Shaka error category; string categories (e.g. "player-logger") are loggerCategory.
            val shakaCat = SHAKA_NUMERIC_CAT_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val loggerCat = LOGGER_STR_CAT_REGEX.find(text)?.groupValues?.getOrNull(1)
            val sev = SHAKA_SEV_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val dataSummary = SHAKA_DATA_REGEX.find(text)?.groupValues?.getOrNull(1)
                ?.replace(Regex("""\s+"""), " ")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.take(160)
            return HotstarShakaError(
                timestampMs = timestampMs,
                code = code,
                category = shakaCat,
                severity = sev,
                message = text.replace(Regex("""\s+"""), " ").trim().take(200),
                dataSummary = dataSummary,
                loggerCategory = loggerCat
            )
        }

        fun isHotstarUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return false
            return host == "hotstar.com" ||
                host.endsWith(".hotstar.com") ||
                host == "jiohotstar.com" ||
                host.endsWith(".jiohotstar.com")
        }

        fun sanitizeUrl(rawUrl: String): Pair<String, String> {
            return try {
                val uri = URI(rawUrl)
                val host = uri.host ?: "unknown"
                val path = uri.rawPath?.takeIf { it.isNotBlank() } ?: "/"
                host to path
            } catch (_: Exception) {
                val withoutQuery = rawUrl.substringBefore('?').substringBefore('#')
                val afterScheme = withoutQuery.substringAfter("://", withoutQuery)
                val host = afterScheme.substringBefore('/').ifBlank { "unknown" }
                val path = "/" + afterScheme.substringAfter('/', "")
                host to path
            }
        }

        fun classifyResource(host: String, path: String): HotstarResourceType {
            val h = host.lowercase()
            val p = path.lowercase()
            return when {
                p.contains("/license") || p.contains("widevine") || p.contains("/drm") ->
                    HotstarResourceType.LICENSE
                p.endsWith(".mpd") || p.endsWith(".m3u8") || p.contains("/manifest") ->
                    HotstarResourceType.MANIFEST
                p.endsWith(".m4s") || p.endsWith(".mp4") || p.endsWith(".cmfv") ||
                    p.endsWith(".cmfa") || p.endsWith(".ts") || p.contains("/init.") ->
                    HotstarResourceType.SEGMENT
                p.contains("/bff") || p.contains("/playback") || p.contains("/play/v") || p.contains("/watch") ->
                    HotstarResourceType.BFF
                p.contains("video-meta.json") || p.endsWith(".json") ->
                    HotstarResourceType.METADATA
                h.contains("cdn") || h.contains("akamaized") || h.contains("cloudfront") ->
                    HotstarResourceType.CDN
                else -> HotstarResourceType.OTHER
            }
        }

        fun classifyErrorCausality(message: String): HotstarErrorCausality {
            val m = message.lowercase()
            return when {
                m.contains("err_pb_1442") ||
                    m.contains("timeouterror") ||
                    m.contains("did not change to ready") ||
                    m.contains("requeststorageaccess") ||
                    m.contains("widevine") ||
                    m.contains("mediakeys") -> HotstarErrorCausality.CAUSAL
                m.contains("video-meta.json") ||
                    m.contains("loading initial props cancelled") -> HotstarErrorCausality.SECONDARY
                m.contains("content security policy") ||
                    m.contains("inline event handler") -> HotstarErrorCausality.UNRELATED
                else -> HotstarErrorCausality.SECONDARY
            }
        }

        /**
         * Passive, read-only observer script injected ONLY on Hotstar domains.
         * Records PerformanceResourceTiming, all 10 HTMLMediaElement lifecycle events,
         * and structured Shaka error objects from window error/unhandledrejection events.
         */
        fun buildPassiveObserverScript(bridgeName: String): String {
            return """
                (function() {
                    if (window.__rbHotstarObserverInstalled) return;
                    window.__rbHotstarObserverInstalled = true;
                    function emit(payload) {
                        try {
                            if (window.$bridgeName && typeof window.$bridgeName.onHotstarEvent === "function") {
                                window.$bridgeName.onHotstarEvent(JSON.stringify(payload));
                            }
                        } catch (_) {}
                    }
                    function sanitizeSrc(src) {
                        if (!src) return "";
                        if (src.indexOf("blob:") === 0) return "blob";
                        try {
                            var u = new URL(src);
                            return u.host + u.pathname;
                        } catch (_) {
                            return String(src).split("?")[0].split("#")[0];
                        }
                    }
                    try {
                        if (typeof PerformanceObserver === "function") {
                            var obs = new PerformanceObserver(function(list) {
                                var entries = list.getEntries();
                                for (var i = 0; i < entries.length; i++) {
                                    var e = entries[i];
                                    var name = (e && e.name) ? String(e.name) : "";
                                    if (!name) continue;
                                    var lower = name.toLowerCase();
                                    if (lower.indexOf("/bff") !== -1 || lower.indexOf("playback") !== -1 ||
                                        lower.indexOf(".mpd") !== -1 || lower.indexOf(".m3u8") !== -1 ||
                                        lower.indexOf("manifest") !== -1 || lower.indexOf("license") !== -1 ||
                                        lower.indexOf("widevine") !== -1 || lower.indexOf("video-meta.json") !== -1 ||
                                        lower.indexOf(".m4s") !== -1 || lower.indexOf(".mp4") !== -1) {
                                        emit({
                                            kind: "perf",
                                            url: name,
                                            initiator: e.initiatorType || "resource",
                                            status: typeof e.responseStatus === "number" ? e.responseStatus : 0,
                                            durationMs: Math.round(e.duration || 0)
                                        });
                                    }
                                }
                            });
                            obs.observe({ type: "resource", buffered: true });
                        }
                    } catch (_) {}

                    function captureShaka(err) {
                        if (!err || typeof err !== "object") return;
                        if (typeof err.code === "number" || typeof err.category === "number") {
                            var dataText = "";
                            try {
                                if (Array.isArray(err.data)) {
                                    dataText = err.data.slice(0, 3).map(function(x) { return String(x); }).join(", ");
                                }
                            } catch (_) {}
                            emit({
                                kind: "shaka_error",
                                code: typeof err.code === "number" ? err.code : -1,
                                category: typeof err.category === "number" ? err.category : -1,
                                severity: typeof err.severity === "number" ? err.severity : -1,
                                message: String(err.message || "Shaka error"),
                                data: dataText
                            });
                        }
                    }
                    try {
                        window.addEventListener("unhandledrejection", function(e) {
                            captureShaka(e && e.reason);
                        });
                        window.addEventListener("error", function(e) {
                            captureShaka(e && e.error);
                        });
                    } catch (_) {}

                    function attachVideo(v) {
                        if (!v || v.__rbWatched) return;
                        v.__rbWatched = true;
                        var events = [
                            "encrypted", "waitingforkey", "loadedmetadata", "loadeddata",
                            "canplay", "playing", "stalled", "waiting", "error", "emptied"
                        ];
                        events.forEach(function(ev) {
                            v.addEventListener(ev, function(e) {
                                var detail = "";
                                if (ev === "encrypted") {
                                    detail = "initDataType=" + (e.initDataType || "unknown");
                                } else if (ev === "loadedmetadata" || ev === "loadeddata") {
                                    detail = (v.videoWidth || 0) + "x" + (v.videoHeight || 0) + " readyState=" + v.readyState;
                                } else if (ev === "error") {
                                    var errCode = v.error ? v.error.code : "none";
                                    var errMsg = v.error ? (v.error.message || "") : "";
                                    detail = "code=" + errCode + " msg=" + errMsg +
                                        " readyState=" + v.readyState + " netState=" + v.networkState +
                                        " src=" + sanitizeSrc(v.currentSrc);
                                } else {
                                    detail = "readyState=" + v.readyState + " netState=" + v.networkState;
                                }
                                emit({ kind: "video", event: ev, detail: detail });
                            });
                        });
                    }
                    try {
                        document.querySelectorAll("video").forEach(attachVideo);
                        new MutationObserver(function() {
                            document.querySelectorAll("video").forEach(attachVideo);
                        }).observe(document.documentElement || document.body, { childList: true, subtree: true });
                    } catch (_) {}
                })();
            """.trimIndent()
        }

        /**
         * Targeted Hotstar WatchPage layout fix:
         * In WebView 157, CSS 100vh/100dvh evaluates to 0px while window.innerHeight is non-zero,
         * causing Hotstar's #page-container (min-height: calc(-322px + 100vh)) and #video-container's
         * parent stage to collapse to 0px height. Only applies when #video-container's parent has 0px height.
         */
        fun buildHotstarStageLayoutFixScript(): String {
            return """
                (function() {
                    if (window.__rbHotstarStageFixInstalled) return;
                    window.__rbHotstarStageFixInstalled = true;
                    function applyStageSize() {
                        try {
                            var vc = document.getElementById("video-container");
                            var stage = vc ? vc.parentElement : null;
                            if (!stage) return;
                            var cursorDiv = stage.parentElement;
                            var h = stage.getBoundingClientRect().height;
                            var ih = window.innerHeight || document.documentElement.clientHeight || 0;
                            if ((h === 0 || stage.dataset.rbFixed === "1") && ih > 0) {
                                stage.dataset.rbFixed = "1";
                                stage.style.position = "relative";
                                stage.style.width = "100%";
                                stage.style.aspectRatio = "16 / 9";
                                stage.style.maxHeight = ih + "px";
                                if (cursorDiv) {
                                    cursorDiv.style.position = "relative";
                                    cursorDiv.style.width = "100%";
                                    cursorDiv.style.height = ih + "px";
                                    var ctrl = cursorDiv.children && cursorDiv.children[0];
                                    if (ctrl && ctrl !== stage && ctrl.getBoundingClientRect().height === 0) {
                                        ctrl.style.position = "absolute";
                                        ctrl.style.inset = "0";
                                        ctrl.style.height = "100%";
                                        ctrl.style.zIndex = "10";
                                    }
                                }
                            }
                        } catch (_) {}
                    }
                    applyStageSize();
                    window.addEventListener("resize", applyStageSize);
                    try {
                        new MutationObserver(applyStageSize).observe(
                            document.documentElement || document.body,
                            { childList: true, subtree: true }
                        );
                    } catch (_) {}
                })();
            """.trimIndent()
        }
    }
}
