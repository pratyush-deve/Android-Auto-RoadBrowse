# RoadBrowse — Phase 1.1: Minimal Google-Inspired Browser Redesign

**Target Module:** `:parked-game-experiment` (`com.pratyush.roadbrowse.gameexp`)  
**Git Checkpoint:** Committed prior to Phase 1.1 changes (`Checkpoint before Phase 1.1 minimal Google-inspired redesign`).  
**Preserved Integration:** `AndroidManifest.xml` (`android:appCategory="game"` + `CAR_LAUNCHER` + `LAUNCHER`) and `ParkedGameBrowserActivity.kt` (single-Activity architecture) remain **100% unchanged**.

---

## 1. Radical Simplification Summary

1. **Google-Inspired Home Screen (`BrowserHomeScreen.kt`):**
   - Contains **only** the centered **RoadBrowse** wordmark and one large, rounded search/address field (`52.dp` height, `28.dp` corner radius) with an embedded `Search` icon.
   - Removed all shortcuts, bookmarks, recent websites, news feeds, extra buttons, and explanatory text.
2. **Google Search as Default (`UrlNavigator.kt`):**
   - Search queries resolve to `https://www.google.com/search?q=<query>`.
   - Direct URLs (`example.com`, `https://example.com`, `google.com`) open directly.
   - DuckDuckGo removed completely.
3. **Single-Tab, Single-WebView Architecture (`AutomotiveBrowserScreen.kt`):**
   - Deleted `BrowserModels.kt` and all tab-management/bookmark/history state.
   - Exactly **one** `WebView` instance exists per Activity session, occupying the full screen when browsing.
4. **Floating Hamburger Menu (3 Actions Only):**
   - Removed the permanent browser toolbar and address bar.
   - Replaced with one compact floating hamburger button (`42.dp` translucent circle) that expands into a floating menu with **exactly three actions**:
     1. **Back** (navigates actual `WebView` history)
     2. **Forward** (navigates actual `WebView` history)
     3. **Fullscreen** (hides the hamburger button and maximizes webpage space, with a minimal `38.dp` exit-fullscreen button and `BackHandler` support)
   - Dismisses automatically on outside tap or action selection.
5. **Preserved WebView Security & Lifecycle:**
   - `javaScriptEnabled = true`, `domStorageEnabled = true`, `allowFileAccess = false`, `allowContentAccess = false`, `MIXED_CONTENT_NEVER_ALLOW`, `http`/`https`-only navigation, `SslErrorHandler.cancel()`, HTML5 `onShowCustomView`/`onHideCustomView` fullscreen, and `onResume`/`onPause`/`destroy()` lifecycle management.

---

## 2. Acceptance Criteria & Verification

| Criterion | Status | Notes |
| :--- | :--- | :--- |
| Home screen contains only RoadBrowse branding and one search field | **PASS** | Verified in `BrowserHomeScreen.kt`. |
| Google is the default search engine (DuckDuckGo removed) | **PASS** | Verified in `UrlNavigator.kt` and `UrlNavigatorTest.kt`. |
| Direct website URLs still work | **PASS** | Verified in `UrlNavigatorTest.kt`. |
| No bookmarks, shortcuts, recent websites, or multiple tabs | **PASS** | `BrowserModels.kt` removed; single `WebView` instance only. |
| Hamburger menu contains only Back, Forward, and Fullscreen | **PASS** | Verified in `AutomotiveBrowserScreen.kt`. |
| Android Auto integration & manifest preserved | **PASS** | `AndroidManifest.xml` & `ParkedGameBrowserActivity.kt` untouched. |
| Debug APK builds & unit tests pass | **PASS** | `:parked-game-experiment:assembleDebug` + `testDebugUnitTest` (`BUILD SUCCESSFUL in 7s`). |
| Phone install & launch (`OPPO CPH2519`, Android 17) | **PASS** | Installed via ADB and launched `ParkedGameBrowserActivity`. |
| DHU rendering & touch interaction | **Ready for user** | Reconnect DHU and open **RoadBrowse Game Exp** to verify the minimal `800 × 400` UI. |
