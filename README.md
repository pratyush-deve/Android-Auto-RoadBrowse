# RoadBrowse — Android Auto Parked Web Browser

**RoadBrowse** is a Kotlin + Jetpack Compose single-`WebView` browser designed for Android Auto (`appCategory="game"` + `CAR_LAUNCHER`) while the vehicle is parked. It pairs a minimal dark automotive UI with a genuine Windows Desktop Chromium browser identity, safe external URI handling, media/DRM compatibility fixes, and built-in runtime diagnostics.

![RoadBrowse Home Screen on Android Auto](assets/screenshots/home-screen.jpg)

---

## Key Features & Engineering Highlights

### 1. Full Desktop Browser Identity (`DesktopIdentityManager.kt`)
- **Dynamic Chromium Version Detection**: Reads the installed System WebView version via `WebViewCompat.getCurrentWebViewPackage()` (falling back to `WebSettings.getDefaultUserAgent()`), avoiding hardcoded browser versions.
- **Windows 10/11 Desktop User-Agent**: Formats `Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/{ACTUAL_VERSION} Safari/537.36`.
- **User-Agent Client Hints (`WebSettingsCompat.setUserAgentMetadata`)**: Configures `mobile=false`, `platform="Windows"`, `platformVersion="15.0.0"`, `architecture="x86"`, `bitness=64`, `model=""`, and matching `Chromium` / `Google Chrome` brand versions when `WebViewFeature.USER_AGENT_METADATA` is supported.
- **Persistent Toggle**: Enabled by default (`SharedPreferences`), with an in-app **Desktop / Mobile** toggle that updates the existing `WebView` in place and reloads without destroying cookies, auth sessions, or history.

![Desktop Browser Identity on YouTube](assets/screenshots/youtube-desktop.jpg)

### 2. Media, EME & Cookie Compatibility (`AutomotiveBrowserScreen.kt`)
- **Protected Media Permission**: `WebChromeClient.onPermissionRequest()` grants `PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID` exclusively on `https://` origins so EME (`com.widevine.alpha`) can initialize.
- **Cookies & Session Persistence**: Enables `setAcceptCookie(true)` and `setAcceptThirdPartyCookies(webView, true)`, and calls `CookieManager.getInstance().flush()` on `ON_PAUSE`, `ON_STOP`, and `onPageFinished()`.
- **Playback Settings**: Sets `mediaPlaybackRequiresUserGesture = false`, `useWideViewPort = true`, `loadWithOverviewMode = true`, and zoom controls (`displayZoomControls = false`).

![Amazon Prime Video Playback](assets/screenshots/prime-video-playback.png)

### 3. Safe External URI & Intent Handling (`ExternalUriHandler.kt`)
- Safely handles `intent://` (sanitizing `component`/`selector`, adding `CATEGORY_BROWSABLE`, falling back to `browser_fallback_url`), `market://` (with HTTPS Play Store web fallback), and resolvable app deep links.
- Blocks unsafe schemes (`file:`, `javascript:`, `content:`, `data:`, `blob:`, `about:`).

### 4. JioHotstar WatchPage `100vh == 0px` Layout Fix (`HotstarDiagnosticsTracker.kt`)
- **Root Cause Found via CDP**: In Android WebView 157, CSS `100vh`/`100dvh` resolved to `0px` while `window.innerHeight` was non-zero (`328px`), causing Hotstar's `#page-container` (`min-height: calc(-322px + 100vh)`) and player stage + controls overlay to collapse to `0px` height even as 1080p H.265 video decoded cleanly.
- **Targeted Fix**: `buildHotstarStageLayoutFixScript()` runs only on Hotstar domains when the stage collapses to `0px`, restoring `aspect-ratio: 16 / 9` and `window.innerHeight` sizing on the player stage and controls overlay.

### 5. Navigation & Clean Home Behavior (`AutomotiveBrowserScreen.kt`, `BrowserHomeScreen.kt`)
- Minimal Google-inspired Home screen with search/URL history suggestions.
- Horizontally scrollable expanding toolbar with **Home**, **Back**, **Forward**, **Refresh / Stop**, **Fullscreen**, **Desktop / Mobile**, and **Diag**.
- Tapping **Home** stops loading, pauses all `<video>`/`<audio>` elements, and calls `webView.onPause()` so no background playback continues.

![Fullscreen Video Playback on Android Auto](assets/screenshots/youtube-fullscreen.jpg)

### 6. Built-In Diagnostics Overlay (`MediaDiagnosticsManager.kt`, `HotstarDiagnosticsTracker.kt`)
- **Device Separation**: Explicitly identifies hardware (`Build.MANUFACTURER`/`MODEL`), Android version/API, `displayId`, and execution environment so phone/DHU tests are never confused with car head-unit tests.
- **8-Section Report + Copy**: Covers Browser Identity, Chromium/WebView, Client Hints, EME/Widevine (per-robustness probe), Native `MediaDrm` (Widevine L1/L3, HDCP), Native `MediaCodecList(ALL_CODECS)` normal vs. `.secure` decoders, JS `MediaCapabilities`, Compatibility Warnings, and sanitized Hotstar timeline/network forensics.

---

## Project Structure

- `parked-game-experiment/src/main/java/com/pratyush/roadbrowse/gameexp/`
  - `ParkedGameBrowserActivity.kt` — Entry activity (`appCategory="game"`, `CAR_LAUNCHER`)
  - `AutomotiveBrowserScreen.kt` — Single-`WebView` browser UI, toolbar, EME/cookie setup, and diagnostics overlay
  - `BrowserHomeScreen.kt` — Minimal Home screen and search/URL bar
  - `UrlNavigator.kt` — URL/search query resolution and scheme checks
  - `DesktopIdentityManager.kt` — Desktop UA, Client Hints metadata, persistence, and JS environment probe
  - `ExternalUriHandler.kt` — Safe `intent://`, `market://`, and deep-link handling
  - `MediaDiagnosticsManager.kt` — Native `MediaDrm`, `ALL_CODECS` audit, async JS EME/codec probe, and report formatter
  - `HotstarDiagnosticsTracker.kt` — Hotstar-only sanitized network/Shaka/video timeline & layout compatibility fix

---

## Build, Test & Run

```bash
# Run unit tests (21 tests across 5 suites)
./gradlew :parked-game-experiment:testDebugUnitTest

# Build debug APK
./gradlew :parked-game-experiment:assembleDebug

# Install & launch on a connected device
adb install -r parked-game-experiment/build/outputs/apk/debug/parked-game-experiment-debug.apk
adb shell am start -n com.pratyush.roadbrowse.gameexp/.ParkedGameBrowserActivity

# Optional: Android Auto Desktop Head Unit (DHU)
adb forward tcp:5277 tcp:5277
desktop-head-unit.exe
```

---

## Observed Streaming Status & Known Limitations

- **YouTube**: Playback works.
- **Amazon Prime Video**: Playback works (after enabling `RESOURCE_PROTECTED_MEDIA_ID`, third-party cookies, and `ExternalUriHandler`).
- **JioHotstar**: 1080p H.265 playback + controls work on titles returning a populated `player_config` (e.g., *Isha*) after the Hotstar stage layout fix; some titles may still receive server-side `ERR_PB_1442` (`player_config: {}`) from BFF.
- **Netflix**: Loads desktop site; playback/session errors (such as `M7701-1003` or `M7111-1957-205064`) depend on Netflix's Widevine/VMP/HDCP and server-side attestation policies, which cannot be bypassed in app code.
- **Android-Native JS Properties**: Public `WebView` APIs cannot override `navigator.platform` or `navigator.maxTouchPoints`, and Android Auto / Gboard controls floating vs. docked keyboard behavior.
