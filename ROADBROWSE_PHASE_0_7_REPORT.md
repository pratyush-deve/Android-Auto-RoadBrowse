# RoadBrowse — Phase 0.7: Direct Embedded Browser Launch Experiment

**Objective:** Implement a complete, full-screen, single-Activity embedded `WebView` browser in an isolated experimental module (`:browser-experiment`) with a separate `CAR_LAUNCHER` entry point so it can be physically tested on a factory-fitted Android Auto head unit.

---

## 1. Preserved Work & Isolated Module

- `:app` (Phase 0 diagnostic dashboard & compatibility probe): **Unchanged**.
- `:webview-experiment` (Phase 0.6 minimal experiment): **Unchanged**.
- Phase 0, 0.5, and 0.6 reports: **Preserved**.
- New isolated module: `:browser-experiment` (`browser-experiment/`)
  - **Normal Phone Entry Point:** `BrowserExperimentActivity` (`android.intent.category.LAUNCHER`)
  - **Separate Android Auto Probe Entry Point:** `CarBrowserLauncherActivity` (`android.intent.category.CAR_LAUNCHER`)
  - **No Category Spoofing:** Does **not** declare `android:appCategory="game"` or `MediaBrowserService`.
  - **Single-Activity Rendering:** Both entry points host `AutomotiveBrowserScreen` directly inside the same Activity; no secondary Activity is ever launched when navigating websites.

---

## 2. Implemented Browser Capabilities

- **Dark Automotive Toolbar:** Charcoal surface (`#151A22`), 48dp touch-friendly buttons (Back, Forward, Reload/Stop, Home), readable URL/search field, Go button, Fullscreen toggle, and thin loading progress bar.
- **URL & Search Support:** `UrlNavigator.resolveInput()` handles `http://`/`https://` URLs, bare domains (`example.com`), and search queries (`https://duckduckgo.com/?q=...`), while blocking `file://`, `content://`, and `javascript:` schemes.
- **WebView Engine & Safety:**
  - `javaScriptEnabled = true`, `domStorageEnabled = true`, hardware acceleration enabled.
  - `allowFileAccess = false`, `allowContentAccess = false`, `MIXED_CONTENT_NEVER_ALLOW`.
  - `SslErrorHandler.cancel()` (never bypasses SSL certificate validation).
  - Zero `@JavascriptInterface` bridges.
  - System `BackHandler` navigates WebView history first.
  - Lifecycle-bound `onResume()`, `onPause()`, and `destroy()`.

---

## 3. Verification Matrix

| Check | Classification | Status | Notes |
| :--- | :--- | :--- | :--- |
| **Debug APK build (`:browser-experiment:assembleDebug`)** | Build-verified | **PASS** | Compiles cleanly targeting API 37 (`minSdk = 26`). |
| **URL & search parsing unit tests (`UrlNavigatorTest`)** | Unit-tested | **PASS** | Verified domain, URL, search query, and scheme blocking. |
| **Normal phone launch (`BrowserExperimentActivity`)** | Ready for physical phone test | **Pending device test** | No phone connected via ADB in this environment. |
| **WebView rendering, JS, DOM storage, Back/Forward/Reload, Touch, Landscape, Fullscreen** | Ready for physical phone test | **Pending device test** | Implemented in `AutomotiveBrowserScreen.kt` with `configChanges` preserving state on rotation. |
| **Android Auto connection & launcher discovery (`CarBrowserLauncherActivity`)** | **DHU-tested / Host-rejected** | **Filtered by `gearhead`** | Tested on `OPPO CPH2519` (Android 17, API 37) with `gearhead 18.1.664444-release` connected to DHU (`CarConnection` code=2, `GhAppLauncherService` at `800x400`). `CAR_LAUNCHER` resolved 2 local activities, but **neither appeared in the Android Auto app grid**. |
| **Browser display on actual factory head unit** | **INCONCLUSIVE** (Factory HU test optional) | **Pending physical HU test** | DHU already filtered the sideloaded `CAR_LAUNCHER` activity; factory head unit is expected to behave identically or more strictly. |

---

## 4. Physical Device & Head-Unit Testing Instructions

1. **Install the Phase 0.7 Experiment APK** onto your Android 17 phone:
   ```bash
   adb install -r browser-experiment/build/outputs/apk/debug/browser-experiment-debug.apk
   ```
2. **Phone-Only Verification:**
   - Open **RoadBrowse Browser Exp** from your phone's app drawer.
   - Verify `https://duckduckgo.com` loads cleanly.
   - Test entering a URL (`example.com`), a search query (`android auto`), Back/Forward/Reload, Home, Fullscreen toggle, and rotating to landscape.
3. **Factory Head-Unit Verification (Vehicle Safely Parked):**
   - Connect your Android 17 phone to the factory-fitted head unit (USB or wireless Android Auto).
   - Open the Android Auto app launcher on the head unit screen.
   - Look for **RoadBrowse AA Browser** (`CarBrowserLauncherActivity`).
   - **Record the actual observed outcome:**
     - If it **does not appear**: Confirm **Host-rejected / Filtered by `gearhead`** (matching Phase 0/0.5/0.6 research).
     - If it **does appear and launches**: Check the top status strip (`RoadBrowse 0.7 • CAR_LAUNCHER Probe • Display <id>`) and test touch scrolling, URL bar input, and Back navigation.
