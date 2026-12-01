# RoadBrowse — Phase 0.6: Same-Activity Embedded WebView Experiment

**Objective:** Evaluate whether an Android Auto-hosted activity can render an embedded `WebView` browser inside the **same Activity** without launching a secondary Activity or disguising the app category.

---

## 1. Isolated Experimental Module

Created standalone Gradle module `:webview-experiment` (`webview-experiment/`) while keeping `:app` and all Phase 0 probe results untouched:
- **Activity:** `SameActivityBrowserExperiment` (`webview-experiment/src/main/java/com/pratyush/roadbrowse/experiment/SameActivityBrowserExperiment.kt`)
- **Manifest:** `webview-experiment/src/main/AndroidManifest.xml`
  - Single exported Activity with `ACTION_MAIN`, `CATEGORY_LAUNCHER`, and `CATEGORY_CAR_LAUNCHER`.
  - **No** `android:appCategory="game"` or `MediaBrowserService` spoofing.
  - **No** secondary Activity for browser rendering.
- **UI & WebView:**
  - Compose address bar, Back/Forward/Reload controls, loading progress bar, display-ID + lifecycle status header, and embedded `AndroidView { WebView }` loading `https://example.com` inside the same Activity.
  - Security: `allowFileAccess = false`, `allowContentAccess = false`, `MIXED_CONTENT_NEVER_ALLOW`, `http`/`https`-only navigation, `SslErrorHandler.cancel()`, and lifecycle-bound `onResume`/`onPause`/`destroy`.

---

## 2. Platform Research: Parked-App & Same-Activity WebView Rules

1. **Standard Android Auto (`CarAppLibrary`):**
   - `CarAppService` renders host-controlled templates (`ListTemplate`, `PaneTemplate`, `NavigationTemplate`). Embedding `android.webkit.WebView` is **not supported**.
2. **Android Auto Parked Apps (Android 15+):**
   - Official documentation (*Build parked apps for cars*) requires:
     - `android.intent.category.CAR_LAUNCHER` on an exported `MAIN` Activity.
     - An explicit supported `android:appCategory` (e.g., `android:appCategory="game"` for games on Android Auto).
     - **Web browsers** are officially documented as **unsupported on projected Android Auto** (available in beta on **Android Automotive OS**, not projected Android Auto).
     - Distribution & compatibility filtering via Google Play (`com.android.vending`) for Android Auto parked apps.
3. **Host Rejection Behaviour (Expected for Sideloaded Same-Activity Browser):**
   - Because `SameActivityBrowserExperiment` does **not** disguise itself as a game (`appCategory="game"`) and is a sideloaded debug APK without Play Store parked-app approval, `com.google.android.projection.gearhead` is expected to **filter it out of the Android Auto car launcher** entirely rather than launching it on the head unit.

---

## 3. Testing Matrix

| Test Case | Environment | Status | Observations |
| :--- | :--- | :--- | :--- |
| **WebView inside normal phone Activity** | Phone (`:webview-experiment`) | **Ready / Builds cleanly** | Single-Activity Compose + `AndroidView(WebView)` compiles and targets API 37 cleanly. |
| **Same-Activity lifecycle (`ON_RESUME`/`ON_PAUSE`/`onDispose`)** | Phone | **Implemented** | `DisposableEffect` + `LifecycleEventObserver` bound to `SameActivityBrowserExperiment`. |
| **Touch interaction, rendering & navigation** | Phone | **Ready for device** | Address bar, Back/Forward/Reload, and `https://example.com` load wired in single Activity. |
| **WebView inside Android Auto-hosted Activity** | Factory Head Unit (Android 17) | **INCONCLUSIVE / Expected Blocked** | Requires physical Android 17 phone + factory head unit test; expected to be filtered by `gearhead` because browsers are unsupported on projected Android Auto and sideloaded APKs lack Play provenance. |

---

## 4. Answers to Phase 0.6 Questions

1. **Can WebView be embedded in the same Activity?**  
   **Yes** on standard Android. `SameActivityBrowserExperiment` embeds `WebView` directly inside a single Jetpack Compose `ComponentActivity` with full navigation controls and lifecycle management.

2. **Does Android Auto permit this presentation?**  
   **No.** Projected Android Auto does not permit arbitrary Activities or embedded `WebView` browsers. Even when an Activity declares `CAR_LAUNCHER`, the Android Auto host (`gearhead`) restricts eligibility to vetted parked-app categories (primarily Games on Android 15+) distributed through Google Play.

3. **Does the supported parked-app integration allow arbitrary WebView content?**  
   **No** on projected Android Auto. Official Android for Cars documentation classifies web browsers as unsupported on Android Auto (parked browser support is for Android Automotive OS, not projected Android Auto).

4. **Can this architecture legitimately support RoadBrowse?**  
   **Not via direct projected Android Auto launch.** A single-Activity embedded `WebView` works cleanly as a **standard Android / AI-Box application**, but it **cannot** be legitimately launched on a stock factory head unit through official projected Android Auto APIs without external hardware (such as an Android AI Box) or an unsupported/rooted workaround.
