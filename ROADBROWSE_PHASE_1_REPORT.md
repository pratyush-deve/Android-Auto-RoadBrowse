# RoadBrowse — Phase 1: Premium Automotive Browser UI Redesign

**Target Module:** `:parked-game-experiment` (`com.pratyush.roadbrowse.gameexp`)  
**Preserved Integration:** `AndroidManifest.xml` (`android:appCategory="game"` + `CAR_LAUNCHER` + `LAUNCHER`) and `ParkedGameBrowserActivity.kt` (single-Activity architecture) remain **completely unchanged**.

---

## 1. UI Redesign Highlights (Optimized for `800 × 400` DHU & Landscape)

1. **Compact `50.dp` Horizontal Toolbar (`AutomotiveBrowserScreen.kt`):**
   - Eliminated the Phase 0.9 status text row and bulky `OutlinedTextField`, giving **~87.5% (`~350.dp`)** of a `400.dp`-tall `800 × 400` display to webpage content.
   - Contains **Back**, **Forward**, **Reload / Stop**, **Rounded Address & Search Field** (with **HTTPS teal lock indicator** and `#38BDF8` focus border), **Go** button, **New Tab** (`+`), and **More Options** (`⋮`).
   - Subtle `2.dp` `LinearProgressIndicator` integrated directly along the bottom edge of the toolbar.
2. **Clean Automotive Home Page (`BrowserHomeScreen.kt`):**
   - Large rounded search / URL bar (`48.dp`), **Shortcuts** chips, **Bookmarks** (add/remove/open), and **Recent Websites** laid out side-by-side on `>= 560.dp` wide landscape screens.
3. **Multi-Tab Support (`BrowserModels.kt`):**
   - Lightweight in-memory tab management (up to `4` tabs) with optional collapsible tab strip and clean `WebView` disposal on tab close or `onDispose`.
4. **Dual Fullscreen Support:**
   - **Chrome-hide Fullscreen:** Hides the `50.dp` toolbar with a floating translucent exit pill.
   - **HTML5 Element Fullscreen (`onShowCustomView` / `onHideCustomView`):** Renders full-bleed inside the same Activity and restores controls on exit or Back press.
5. **Preserved Security & Functionality:**
   - `javaScriptEnabled = true`, `domStorageEnabled = true`, `allowFileAccess = false`, `allowContentAccess = false`, `MIXED_CONTENT_NEVER_ALLOW`, `http`/`https`-only navigation, `SslErrorHandler.cancel()`, `BackHandler` history navigation, and lifecycle `onResume`/`onPause`/`destroy()`.

---

## 2. Verification Summary

| Check | Status | Notes |
| :--- | :--- | :--- |
| **APK Build (`:parked-game-experiment:assembleDebug`)** | **PASS** | `BUILD SUCCESSFUL in 16s`, targets API 37. |
| **Unit Tests (`:parked-game-experiment:testDebugUnitTest`)** | **PASS** | `UrlNavigatorTest` passed (URL, domain, search, scheme blocking, HTTPS & host extraction). |
| **Android 17 Phone Install & Launch (`OPPO CPH2519`)** | **PASS** | Installed via ADB and launched `ParkedGameBrowserActivity` cleanly. |
| **Android Auto Manifest & `CAR_LAUNCHER` Preserved** | **PASS** | `AndroidManifest.xml` and `ParkedGameBrowserActivity.kt` unmodified. |
| **DHU Interactive Check** | **Ready for user** | Reconnect DHU (`adb -s ZL7PIVEEAQKN9HBI forward tcp:5277 tcp:5277`) and open **RoadBrowse Game Exp** to inspect the redesigned `800 × 400` UI, Home screen, address bar, and fullscreen mode. |
