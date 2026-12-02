package com.pratyush.roadbrowse.gameexp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HotstarDiagnosticsTrackerTest {

    @Test
    fun `isHotstarUrl matches hotstar and jiohotstar domains only`() {
        assertTrue(HotstarDiagnosticsTracker.isHotstarUrl("https://www.hotstar.com/in"))
        assertTrue(HotstarDiagnosticsTracker.isHotstarUrl("https://www.jiohotstar.com/in/home"))
        assertFalse(HotstarDiagnosticsTracker.isHotstarUrl("https://www.netflix.com"))
        assertFalse(HotstarDiagnosticsTracker.isHotstarUrl("https://www.primevideo.com"))
        assertFalse(HotstarDiagnosticsTracker.isHotstarUrl(null))
    }

    @Test
    fun `sanitizeUrl strips query parameters and tokens`() {
        val (host, path) = HotstarDiagnosticsTracker.sanitizeUrl(
            "https://apix.hotstar.com/play/v1/playback/content/123?token=SECRET&hdnea=abc#frag"
        )
        assertEquals("apix.hotstar.com", host)
        assertEquals("/play/v1/playback/content/123", path)
    }

    @Test
    fun `classifyResource distinguishes BFF, manifest, license, and metadata`() {
        assertEquals(
            HotstarResourceType.BFF,
            HotstarDiagnosticsTracker.classifyResource("apix.hotstar.com", "/play/v1/playback/content/123")
        )
        assertEquals(
            HotstarResourceType.MANIFEST,
            HotstarDiagnosticsTracker.classifyResource("hses.akamaized.net", "/videos/master.mpd")
        )
        assertEquals(
            HotstarResourceType.LICENSE,
            HotstarDiagnosticsTracker.classifyResource("drm.hotstar.com", "/widevine/license")
        )
        assertEquals(
            HotstarResourceType.METADATA,
            HotstarDiagnosticsTracker.classifyResource("hscdn.hotstar.com", "/assets/video-meta.json")
        )
    }

    @Test
    fun `classifyErrorCausality separates causal, secondary, and unrelated errors`() {
        assertEquals(
            HotstarErrorCausality.CAUSAL,
            HotstarDiagnosticsTracker.classifyErrorCausality("ERR_PB_1442 (BFF)")
        )
        assertEquals(
            HotstarErrorCausality.CAUSAL,
            HotstarDiagnosticsTracker.classifyErrorCausality("TimeoutError — content state did not change to Ready within 20000ms")
        )
        assertEquals(
            HotstarErrorCausality.CAUSAL,
            HotstarDiagnosticsTracker.classifyErrorCausality("requestStorageAccess: Permission denied")
        )
        assertEquals(
            HotstarErrorCausality.SECONDARY,
            HotstarDiagnosticsTracker.classifyErrorCausality("Loading initial props cancelled.")
        )
        assertEquals(
            HotstarErrorCausality.UNRELATED,
            HotstarDiagnosticsTracker.classifyErrorCausality("Executing inline event handler violates Content Security Policy.")
        )
    }

    @Test
    fun `dispatched requests do not imply HTTP 200 and response errors are distinguished`() {
        val tracker = HotstarDiagnosticsTracker()
        tracker.recordRequest(
            method = "POST",
            rawUrl = "https://www.jiohotstar.com/api/internal/bff/v2/start?token=SECRET",
            isForMainFrame = false
        )
        tracker.recordHttpError(
            method = "GET",
            rawUrl = "https://hscdn.hotstar.com/assets/video-meta.json?sig=123",
            statusCode = 404,
            isForMainFrame = false,
            reasonPhrase = "Not Found"
        )
        tracker.recordNetworkFailure(
            method = "POST",
            rawUrl = "https://drm.hotstar.com/widevine/license?auth=xyz",
            errorCode = -2,
            description = "ERR_NAME_NOT_RESOLVED",
            isForMainFrame = false
        )
        tracker.recordPerformanceTiming(
            rawUrl = "https://www.jiohotstar.com/api/internal/bff/v2/start?token=SECRET",
            initiatorType = "fetch",
            responseStatus = 200,
            durationMs = 145L
        )

        val records = tracker.getNetworkRecords()
        assertEquals(4, records.size)
        assertEquals(HotstarRecordOutcome.DISPATCHED_STATUS_UNKNOWN, records[0].outcome)
        assertEquals(null, records[0].statusCode)
        assertEquals(HotstarRecordOutcome.HTTP_ERROR, records[1].outcome)
        assertEquals(404, records[1].statusCode)
        assertEquals(HotstarRecordOutcome.NETWORK_ERROR, records[2].outcome)
        assertEquals(HotstarRecordOutcome.PERF_OBSERVED, records[3].outcome)
        assertEquals(200, records[3].statusCode)

        val summary = tracker.formatSummary()
        assertTrue(summary.contains("DISPATCHED (status=unknown)"))
        assertTrue(summary.contains("HTTP 404"))
        assertTrue(summary.contains("net_error=-2"))
        assertTrue(summary.contains("HTTP 200 in 145ms"))
        assertFalse(summary.contains("SECRET"))
        assertFalse(summary.contains("sig=123"))
        assertFalse(summary.contains("auth=xyz"))
    }

    @Test
    fun `timeline marks missing steps as NOT OBSERVED and Shaka 7000 alone is not forced to DRM`() {
        val tracker = HotstarDiagnosticsTracker()
        tracker.recordPerformanceTiming(
            rawUrl = "https://www.jiohotstar.com/api/internal/bff/v2/start",
            initiatorType = "fetch",
            responseStatus = 200,
            durationMs = 120L
        )
        tracker.recordRequest(
            method = "GET",
            rawUrl = "https://hses.akamaized.net/videos/master.mpd",
            isForMainFrame = false
        )
        tracker.recordJsOrPlayerEvent("console.error", "Shaka Error code: 7000 LOAD")

        val timeline = tracker.buildPlaybackTimeline()
        assertEquals(11, timeline.size)
        assertEquals(TimelineStatus.OK, timeline[0].status) // BFF start request
        assertEquals(TimelineStatus.OK, timeline[1].status) // Playback configuration received
        assertEquals(TimelineStatus.REQUESTED, timeline[2].status) // Manifest request initiated
        assertEquals(TimelineStatus.NOT_OBSERVED, timeline[3].status) // Manifest response
        assertTrue(timeline[3].detail.contains("NOT OBSERVED"))
        assertEquals(TimelineStatus.NOT_OBSERVED, timeline[5].status) // Encrypted event
        assertEquals(TimelineStatus.CDP_REQUIRED, timeline[6].status) // MediaKeys initialization
        assertEquals(TimelineStatus.CDP_REQUIRED, timeline[7].status) // License request
        assertEquals(TimelineStatus.CDP_REQUIRED, timeline[8].status) // License response
        assertEquals(TimelineStatus.OK, timeline[10].status) // Playback failed

        val (classification, _) = tracker.classifyFailure()
        assertEquals(HotstarFailureClassification.UNKNOWN, classification)
    }

    @Test
    fun `parseShakaErrorFromText extracts nested multiline Shaka fields and separates logger category`() {
        val multilineLog = """
            {
              "category": "player-logger",
              "event": "playback_error",
              "error": {
                "code": 7000,
                "category": 7,
                "severity": 2,
                "data": [
                  "LOAD_INTERRUPTED",
                  "abort"
                ]
              }
            }
        """.trimIndent()

        val parsed = HotstarDiagnosticsTracker.parseShakaErrorFromText(multilineLog)
        assertEquals(7000, parsed?.code)
        assertEquals(7, parsed?.category)
        assertEquals(2, parsed?.severity)
        assertEquals("player-logger", parsed?.loggerCategory)
        assertTrue(parsed?.dataSummary?.contains("LOAD_INTERRUPTED") == true)
    }

    @Test
    fun `classifyFailure distinguishes license, manifest, and decoder failures`() {
        val licenseTracker = HotstarDiagnosticsTracker()
        licenseTracker.recordHttpError(
            method = "POST",
            rawUrl = "https://drm.hotstar.com/widevine/license",
            statusCode = 403,
            isForMainFrame = false
        )
        assertEquals(HotstarFailureClassification.WIDEVINE_LICENSE_FAILURE, licenseTracker.classifyFailure().first)

        val manifestTracker = HotstarDiagnosticsTracker()
        manifestTracker.recordHttpError(
            method = "GET",
            rawUrl = "https://hses.akamaized.net/videos/master.mpd",
            statusCode = 403,
            isForMainFrame = false
        )
        assertEquals(HotstarFailureClassification.MANIFEST_HTTP_FAILURE, manifestTracker.classifyFailure().first)

        val decoderTracker = HotstarDiagnosticsTracker()
        decoderTracker.recordJsOrPlayerEvent("video.error", "code=3 msg=PIPELINE_ERROR_DECODE readyState=1 netState=2 src=blob")
        assertEquals(HotstarFailureClassification.DECODER_INITIALIZATION_FAILURE, decoderTracker.classifyFailure().first)
    }

    @Test
    fun `formatSummary reports X-Requested-With allow-list support and Hotstar suppression status`() {
        val tracker = HotstarDiagnosticsTracker()
        tracker.updateRequestedWithStatus(supported = true, suppressedForHotstar = true)
        val summary = tracker.formatSummary()
        assertTrue(summary.contains("X-Requested-With AllowList: supported=true, suppressedForHotstar=true"))
    }
}
