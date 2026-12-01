# RoadBrowse — Phase 0.8: Android Auto Launcher Discovery Investigation

**Device:** `OPPO CPH2519` (`ZL7PIVEEAQKN9HBI`) — **Android 17 (API 37)**  
**Android Auto Host:** `com.google.android.projection.gearhead` `18.1.664444-release` (`181664444`, `targetSdk=37`, installed by `com.android.vending`)  
**Projection Environment:** Desktop Head Unit (DHU), `800x400` virtual display (`GhAppLauncherService`, `LauncherCarAppService`, `TemplateService`)

---

## 1. Evidence Collected via ADB (`dumpsys` & `logcat`)

### 1.1 Installed Package & Manifest Inspection (`dumpsys package`)
Both `com.pratyush.roadbrowse` (`:app`) and `com.pratyush.roadbrowse.browserexp` (`:browser-experiment`) were inspected directly on the Android 17 device:

- **Intent Filters & Exported State:**
  - `com.pratyush.roadbrowse/.car.CarLauncherProbeActivity`: `android.intent.action.MAIN` + `android.intent.category.CAR_LAUNCHER` (`exported=true`).
  - `com.pratyush.roadbrowse.browserexp/.CarBrowserLauncherActivity`: `android.intent.action.MAIN` + `android.intent.category.CAR_LAUNCHER` (`exported=true`).
- **Installer Provenance (`dumpsys package`):**
  - `installerPackageName=null`
  - `initiatingPackageName=com.android.shell`
  - `originatingPackageName=null`
  - `packageSource=1` (ADB / local shell install)
- **Application Category:** Not set (default undefined; neither `game` nor `media` spoofed).

### 1.2 Android Auto Host Services & `logcat` Findings
- `dumpsys activity services com.google.android.projection.gearhead` confirmed active projection services:
  - `GhAppLauncherService` (`pid=6371`, `displayId 11`, `800x400`, `TemplateView` resumed)
  - `LauncherCarAppService` (`com.google.android.apps.auto.components.system.applauncher.LauncherCarAppService`)
  - `TemplateService` (`com.google.android.projection.gearhead/.apphost.TemplateService`)
- `logcat` confirmed `GH.ConnLoggerV2: SESSION_CONNECTED` (`pid=4562`) and active `GhostActivity` / `TemplateView` rendering.
- **Important Negative Observation on Logging:** `gearhead 18.1.664444-release` does **not** emit verbose per-package launcher filtering or rejection lines to `logcat` (no `roadbrowse`, `CAR_LAUNCHER`, or validator rejection strings were printed by `gearhead`). Therefore, the exact internal `gearhead` predicate is not directly logged in release builds; however, the mismatch between our `dumpsys package` state and official Android Auto eligibility rules is directly observable.

---

## 2. Official Launcher Requirements vs. RoadBrowse State

| Requirement | Official Documentation | RoadBrowse Observed State |
| :--- | :--- | :--- |
| **`CAR_LAUNCHER` intent filter** | Required on an exported `MAIN` activity for Android 15+ Android Auto parked apps. | **Satisfied** (resolved 2 local activities). |
| **Supported Parked App Category** | Projected Android Auto parked apps support **Games** (`android:appCategory="game"`). **Web Browsers** are officially **unsupported** on projected Android Auto (beta on AAOS only). | **Not satisfied** (no `game` spoofing; RoadBrowse is a browser). |
| **Google Play Distribution** | Parked apps for Android Auto must be distributed and vetted through **Google Play** (`com.android.vending`) with Play Store compatibility filtering. | **Not satisfied** (`installerPackageName=null`, `initiatingPackageName=com.android.shell`). |

---

## 3. Legitimate Alternatives Evaluated

1. **`CarAppLibrary` (`androidx.car.app`) Templates:**
   - `CarAppService` is officially supported for Navigation, POI, Weather, and IoT apps, and **does** appear in `LauncherCarAppService` when properly configured/distributed.
   - **Limitation:** `CarAppLibrary` only renders host-controlled templates (`ListTemplate`, `PaneTemplate`, `GridTemplate`, `NavigationTemplate`). It **cannot** host or render an embedded `WebView`.
2. **Media (`MediaBrowserService`) / Messaging Models:**
   - Audio-only / notification-only; cannot render web pages.
3. **Android Automotive OS (AAOS) vs. Projected Android Auto:**
   - AAOS supports parked browsers (`APP_BROWSER`) natively on vehicle hardware, whereas projected Android Auto (`gearhead`, including SDK 37 / `18.1.664444-release`) does not.
4. **Android 17 (API 37) Capabilities:**
   - No new Android 17 API exposes `WebView` or unvetted `CAR_LAUNCHER` browser apps on projected Android Auto.

---

## 4. Answers to Phase 0.8 Questions

1. **Why does intent resolution succeed but launcher visibility fail?**  
   Android's `PackageManager` resolves any locally declared `MAIN` + `CAR_LAUNCHER` intent filter (`2` activities found), which only measures **local manifest discoverability**. Android Auto's `LauncherCarAppService` / `GhAppLauncherService` applies its own host-side eligibility filter—excluding sideloaded packages (`installerPackageName=null`, `com.android.shell`) and non-eligible categories (browsers / undefined `appCategory`).

2. **Is there a documented way to make a browser visible in the projected Android Auto launcher?**  
   **No.** There is no officially documented mechanism to surface a general-purpose `WebView` browser in the projected Android Auto launcher.

3. **Is Play Store eligibility mandatory for this integration?**  
   **Yes, for official `CAR_LAUNCHER` parked apps** (such as games), Google Play distribution and category review are part of the documented Android Auto parked-app pipeline—and even Play-distributed browsers are unsupported on projected Android Auto.

4. **Are there any legitimate alternative launch mechanisms?**  
   - **Within projected Android Auto:** Only template-based `CarAppService` apps (no `WebView` rendering) or supported `MediaBrowserService` / Game parked apps.
   - **Outside `gearhead` projection:** Running RoadBrowse natively on an **Android AI Box** plugged into the car's wired CarPlay/Android Auto port, or running it directly on the phone/tablet.

5. **Which experiment should be performed next?**  
   - **Stop `CAR_LAUNCHER` manifest experiments**—repeating manifest tweaks will not make a sideloaded browser eligible in `gearhead 18.1`.
   - **Next practical step:** Decide between:
     1. **Hardware path (Recommended for in-dash browser):** Test `:browser-experiment` (`browser-experiment-debug.apk`) on an **Android AI Box** connected to your factory head unit.
     2. **Phone-only / Parked companion path:** Develop RoadBrowse as a standalone parked-use browser on the phone/tablet, or if you want an Android Auto launcher icon strictly for **text/reader-mode web summaries** (no `WebView`), prototype a `CarAppService` `ListTemplate`/`PaneTemplate` companion.
