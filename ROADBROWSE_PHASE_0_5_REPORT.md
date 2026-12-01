# RoadBrowse — Phase 0.5: Post-Implementation Technical Audit

**Audit Date:** 2026-12-01  
**Scope:** Verification of Phase 0 research claims, Fermata Auto source inspection, external hardware taxonomy, codebase audit, and architectural decision.

---

## 1. Verification & Classification of Phase 0 Research Claims

Every major claim from `ROADBROWSE_PHASE_0_REPORT.md` has been re-examined and classified:

| Claim | Classification | Verification Notes |
| :--- | :--- | :--- |
| **Web browsers are unsupported on projected Android Auto; supported (beta) on AAOS** | **Officially documented** | Android for Cars docs (*Build parked apps for cars*): parked browsers target AAOS (`APP_BROWSER`), while Android Auto parked-app support (Android 15+) is focused on Games (`CAR_LAUNCHER` + `appCategory="game"`). |
| **Standard `CarAppLibrary` templates cannot embed arbitrary `WebView` layouts** | **Officially documented** | `androidx.car.app` restricts UI to host-rendered templates (`ListTemplate`, `PaneTemplate`, `NavigationTemplate`, etc.). |
| **`CAR_LAUNCHER` + `appCategory` manifest rules for Android Auto parked apps** | **Officially documented** | Documented in Android 15+ parked-app guides; requires `CAR_LAUNCHER` on an exported `MAIN` activity and a supported `android:appCategory`. |
| **`APP_BROWSER` does not grant browser launch on projected Android Auto** | **Officially documented** | `APP_BROWSER` is documented for AAOS/standard Android browsers, not projected Android Auto. |
| **`CarConnection` (`androidx.car.app.connection.CarConnection`) reports projection state** | **Officially documented & Confirmed through source code** | Implemented in `ProjectionStateManager.kt` using `androidx.car.app:app:1.7.0`. |
| **Google Play Store installer provenance (`com.android.vending`) enforced by `gearhead` on Android 14–17** | **Community-reported** | Widely reported by Android Auto developer/modding communities (AAAD, Fermata, XDA, GitHub issues) that `gearhead` filters out sideloaded APKs on Android 14+. Not published as a detailed public specification by Google; **cannot be treated as a universal API contract without physical head-unit testing**. |
| **KingInstaller / AAAD installer-spoofing blocked on Android 14+** | **Community-reported** | Reported across AAAD/Fermata issue trackers; Android 14 package-manager/session changes broke installer-name spoofing. |
| **Root (Magisk + Zygisk + LSPosed) required to hook `gearhead` for unvetted apps** | **Confirmed through source code & Community-reported** | Confirmed in `AndreyPavlenko/Fermata`: `fermata/src/auto/AndroidManifest.xml` explicitly declares `xposedmodule=true` and `xposed-api-82.jar` (`XposedEventDispatcherService`). |
| **AAWireless Developer/Debug Mode surfaces third-party apps without root** | **Community-reported** | Reported by AAWireless users on Android 14/15; depends on dongle firmware and `gearhead` behavior, so it is **unverified on Android 17** until physically tested. |
| **Android 17 (API 37) head-unit behavior for `CarLauncherProbeActivity`** | **Unverified** | Requires physical test on the target Android 17 phone + factory-fitted head unit. |

---

## 2. Fermata Auto Source & License Inspection

**Repository:** `https://github.com/AndreyPavlenko/Fermata`  
**License:** **GNU General Public License v3.0 (GPL-3.0)** (`LICENSE` in repository root).

### Exact Source Findings
1. **Legacy Projection SDK (`aauto.aar`) — Not Car App Library for main UI:**
   - `fermata/build.gradle`: Includes `implementation files('lib/auto/aauto.aar')` and `compileOnly files('lib/auto/xposed-api-82.jar')`, alongside `autoImplementation libs.androidxCarApp`.
   - `fermata/src/auto/java/me/aap/fermata/auto/CarService.java`: Extends `com.google.android.apps.auto.sdk.CarActivityService` (legacy, deprecated Android Auto SDK) and returns `MainCarActivity.class` from `getCarActivity()`.
   - `fermata/src/auto/AndroidManifest.xml`: Registers `CarService` and `MirrorService` with `com.google.android.gms.car.category.CATEGORY_PROJECTION` and `com.google.android.gms.car.category.CATEGORY_PROJECTION_OEM`.
2. **Car App Library Misuse for Full-Screen Mirroring (`MirrorServiceFS`):**
   - `fermata/src/auto/AndroidManifest.xml`: Registers `me.aap.fermata.auto.MirrorServiceFS` with `androidx.car.app.CarAppService` and `androidx.car.app.category.NAVIGATION`, requesting `androidx.car.app.ACCESS_SURFACE` and `androidx.car.app.NAVIGATION_TEMPLATES`.
   - Uses `MediaProjection` (`ProjectionService` with `foregroundServiceType="mediaProjection"`) and `AccessibilityEventDispatcherService` (`BIND_ACCESSIBILITY_SERVICE`) to mirror phone UI and inject touch events.
3. **Built-in Xposed / LSPosed Hooks:**
   - `fermata/src/auto/AndroidManifest.xml`: Declares `xposedmodule=true`, `xposedscope`, and `XposedEventDispatcherService`.
4. **Browser Presentation:**
   - `fermata/src/auto/java/me/aap/fermata/auto/MainCarActivity.java`: Imports `android.webkit.WebView` and renders its UI inside the legacy `CarActivity` window hierarchy.

### Reusability & Legal Verdict
- **Can its code be legally reused or extended?** Only if the entire resulting project is licensed under **GPL-3.0** and source-distributed.
- **Should RoadBrowse extend or reuse it?** **No.** Its integration relies on: (a) legacy `aauto.aar` (`CarActivityService`), (b) disguising a mirroring service as `androidx.car.app.category.NAVIGATION`, and (c) Xposed/Accessibility/MediaProjection hooks. None of these are maintainable, clean, or compliant with RoadBrowse's design goals.

---

## 3. External Hardware Options Taxonomy

External hardware devices fall into **four distinct categories** that are **not interchangeable**:

| Category | Examples | How It Works | Runs Arbitrary Browser Without Phone Root? | Trade-offs |
| :--- | :--- | :--- | :--- | :--- |
| **1. Standard Wireless AA Adapters** | Motorola MA1, Carsifi | Bridges wired USB Android Auto to wireless Wi-Fi/Bluetooth. | **No.** Enforces standard `gearhead` rules. | Zero customization; cannot bypass AA launcher filtering. |
| **2. Customizable / Proxy AA Adapters** | AAWireless, `aa-proxy-rs` (Raspberry Pi) | Bridges AA wirelessly while allowing companion-app DPI/developer flags or MITM protocol tweaks. | **Partially / Community-reported.** AAWireless Developer Mode can expose sideloaded AA apps on some versions, but still relies on `gearhead` & legacy app support. | Fragile across `gearhead` / Android 17 updates. |
| **3. Standalone Android AI Boxes** | Carlinkit / Ottocast AI Box | Plugs into the car's wired CarPlay/AA port and **runs its own full Android OS** on the car screen (using CarPlay/AA video protocol as a display sink). | **Yes.** Runs native Android APKs (including any `WebView` browser) directly on the box hardware, completely independent of phone Android Auto. | Requires purchasing dedicated hardware (~$100–$200); uses a separate Android OS instance. |
| **4. Screen-Mirroring Hardware** | Dedicated CarPlay/AA mirror dongles | Mirrors the phone's video output (e.g., via Cast/USB display) onto the head unit. | **Yes (via phone mirror).** Touchback support varies widely by head unit and dongle. | Often poor aspect-ratio scaling and unreliable touchscreen return channel. |

---

## 4. Codebase Audit (Phase 0 Implementation)

Reviewed files:
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/pratyush/roadbrowse/car/AutoCompatibilityProbe.kt`
- `app/src/main/java/com/pratyush/roadbrowse/car/CarLaunchManager.kt`
- `app/src/main/java/com/pratyush/roadbrowse/car/ProjectionStateManager.kt`
- `app/src/main/java/com/pratyush/roadbrowse/car/ParkedStateHandler.kt`
- `app/src/main/java/com/pratyush/roadbrowse/browser/BrowserPlaceholder.kt`
- `app/src/main/java/com/pratyush/roadbrowse/diagnostics/DiagnosticLogger.kt`

### Audit Findings
- **Incorrect assumptions:** None found. `AutoCompatibilityProbe` explicitly refuses to mark `CAR_LAUNCHER` or `BROWSER_ACTIVITY_LAUNCH_AVAILABILITY` as `PASS` based on local `PackageManager` resolution; both return `INCONCLUSIVE` until a physical non-default display launch is observed.
- **API usage & Permissions:** `INTERNET` and `<queries>` (for `com.google.android.projection.gearhead`, `CAR_LAUNCHER`, and `APP_BROWSER`) are properly declared in `AndroidManifest.xml`. `PackageManager` APIs guard `TIRAMISU` (`PackageInfoFlags`/`ResolveInfoFlags`) and `P` (`longVersionCode`) and `R` (`getInstallSourceInfo`).
- **Lifecycle safety:** `ProjectionStateManager` and `ParkedStateHandler` register observers on the main thread in `RoadBrowseApplication.onCreate()`. `BrowserPlaceholder` binds `WebView.onResume()`/`onPause()`/`destroy()` via `DisposableEffect` and `LifecycleEventObserver`.
- **WebView security:** `allowFileAccess = false`, `allowContentAccess = false`, `MIXED_CONTENT_NEVER_ALLOW`, `http`/`https`-only scheme filtering, `SslErrorHandler.cancel()`, and zero `@JavascriptInterface` bridges.
- **Result:** **No genuine defects found.** No Phase 0 code modifications were needed.

---

## 5. Phase 0.5 Decision Matrix

1. **Is direct Android Auto browser launch technically possible through supported APIs?**  
   **No** *(Confidence: High — Officially documented)*. Projected Android Auto does not support general-purpose web browsers or arbitrary `WebView` activities.
2. **What workaround mechanisms remain technically viable?**  
   On **Android 14–17**, software-only sideloading (KingInstaller/AAAD) is **not** viable without **root (Magisk + LSPosed)** or **AAWireless Developer Mode** *(Confidence: Medium-High — Community-reported, pending Android 17 hardware test)*.
3. **Can Fermata Auto be extended to host RoadBrowse?**  
   **No** *(Confidence: High — Confirmed through source code)*. It is GPL-3.0, relies on deprecated `aauto.aar` (`CarActivityService`), Navigation-category spoofing (`MirrorServiceFS`), and Xposed/Accessibility hooks.
4. **Is external hardware a realistic alternative?**  
   **Yes — specifically an Android AI Box (Category 3)** *(Confidence: High)*. Because it runs a standalone Android OS over the head unit's CarPlay/AA video channel, RoadBrowse could run as a native parked browser APK without phone root or `gearhead` hacks.
5. **What is the least complicated approach for a personal-use project?**  
   1. Complete the **Phase 0.6 Same-Activity Embedded WebView Experiment** and test the Phase 0 APK on the physical Android 17 phone + factory head unit.  
   2. If `gearhead` blocks `CarLauncherProbeActivity` (expected), use an **Android AI Box** (or dedicated parked-mode phone mount) to host RoadBrowse cleanly as a standard Android app with automotive-sized UI, rather than rooting the daily-driver phone.
