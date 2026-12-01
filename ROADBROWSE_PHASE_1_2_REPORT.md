# RoadBrowse — Phase 1.2: Horizontal Expanding Menu + Webpage Loading Indicator

**Target Module:** `:parked-game-experiment` (`com.pratyush.roadbrowse.gameexp`)  
**Preserved Integration:** `AndroidManifest.xml`, `ParkedGameBrowserActivity.kt`, Google Search default (`UrlNavigator.kt`), minimal Home screen (`BrowserHomeScreen.kt`), single-`WebView` architecture, and WebView security settings remain **unchanged**.

---

## 1. Implemented Changes (`AutomotiveBrowserScreen.kt`)

### 1.1 Horizontal Expanding Navigation Bar
- Replaced the vertical `DropdownMenu` with a horizontal expanding pill next to the floating hamburger button.
- **Collapsed:** Displays only the `42.dp` circular hamburger button.
- **Expanded:** Smoothly animates open (`expandHorizontally` + `fadeIn` + `scaleIn`) with **exactly three actions**:
  1. **Back** (icon + `"Back"`, enabled when `!isHome && canGoBack`)
  2. **Forward** (icon + `"Forward"`, enabled when `!isHome && canGoForward`)
  3. **Fullscreen** (icon + `"Fullscreen"`)
- **Dismissal:** Collapses smoothly when tapping the hamburger button again, tapping outside (via transparent `detectTapGestures` scrim), pressing Back, or selecting any action.

### 1.2 Centered Webpage Loading Indicator
- Added a centered Compose overlay (`CircularProgressIndicator` in `#38BDF8` + `"Loading..."` label inside a dark translucent pill) over the `WebView` area when `!isHome && isLoading`.
- **Callbacks & Threading:**
  - `onPageStarted()`, `onPageFinished()`, `onProgressChanged()`, `onReceivedError()`, `onReceivedHttpError()`, and `onReceivedSslError()` dispatch state updates to `Handler(Looper.getMainLooper())` without blocking the UI thread.
  - Redirects keep `isLoading = true` until `onPageFinished()` or `progress >= 100`.
  - Errors immediately stop the loading animation (`isLoading = false`) and display a subtle error banner with **Retry** (`webView.reload()`) and **Dismiss**.
- Single `WebView` instance is preserved across Compose recompositions (`remember { createSingleWebView(...) }`).

---

## 2. Acceptance Criteria & Verification

| Criterion | Status | Notes |
| :--- | :--- | :--- |
| Hamburger expands into horizontal row (Back, Forward, Fullscreen) | **PASS** | Vertical `DropdownMenu` removed completely. |
| Smooth horizontal expand/collapse + outside-tap & action dismissal | **PASS** | Uses `AnimatedVisibility` + `detectTapGestures` scrim. |
| Centered circular loading indicator during page load | **PASS** | `CircularProgressIndicator` + `"Loading..."` overlay. |
| Loading indicator stops on finish or error (with Retry) | **PASS** | Handled across `onPageFinished`, `onProgressChanged`, and all error callbacks. |
| Google Search, single-WebView, and Android Auto integration preserved | **PASS** | Manifest and Activity untouched. |
| Debug APK build & unit tests (`assembleDebug` + `testDebugUnitTest`) | **PASS** | `BUILD SUCCESSFUL in 5s`. |
| Installed & launched on `OPPO CPH2519` (Android 17) | **PASS** | Verified via ADB (`ParkedGameBrowserActivity`). |
