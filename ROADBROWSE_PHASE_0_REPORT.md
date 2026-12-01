# RoadBrowse — Phase 0 Report

## 1. Executive Overview
Phase 0 of **RoadBrowse** establishes a technically honest, public-API-only **Android Auto Compatibility Probe**, a **secure standalone WebView placeholder**, and a **premium dark automotive diagnostic dashboard** targeting **Android 17 (API 37)** (`minSdk = 26`, `targetSdk = 37`).

No unsafe bypasses, fake media/game category spoofing, root hooks, or SSL certificate bypasses were implemented.

---

## 2. Direct Answers to Phase 0 Questions

### 1. Can a normal WebView activity be launched on Android Auto?
**No — not on stock, unrooted projected Android Auto.**
Android Auto (`com.google.android.projection.gearhead`) restricts standard apps to template-based categories (`CarAppLibrary` / `MediaBrowserService`), which cannot embed arbitrary `WebView` layouts. Even for the Android 15+ **Parked Apps** framework, sideloaded APKs without Play Store installer provenance and category vetting are filtered out by the host.

### 2. Is a browser officially supported on ordinary Android Auto?
**No.**
Official Android for Cars documentation classifies **Web Browsers** as supported (in beta) on **Android Automotive OS (AAOS)**, and **unsupported** on **projected Android Auto** (where parked-app support on Android 15+ is focused on Games).

### 3. Does `CAR_LAUNCHER` provide the required functionality?
**Not by itself.**
Adding `android.intent.category.CAR_LAUNCHER` to an isolated activity (`CarLauncherProbeActivity`) makes the activity **locally discoverable** via `PackageManager`, which is only 1 of 5 conditions (Installed → Discoverable → Eligible → Launchable → Usable). On Android 14–17, `com.google.android.projection.gearhead` enforces Play Store installer provenance (`com.android.vending`) and category allowlisting, so a sideloaded debug APK is expected to be filtered out by the host.

### 4. Does `APP_BROWSER` provide the required functionality?
**No.**
`android.intent.category.APP_BROWSER` is the standard Android browser category used by AAOS parked browsers and phone browsers. It does **not** grant browser launch eligibility on projected Android Auto.

### 5. What happens on the actual factory-fitted head unit?
**Currently `INCONCLUSIVE` (requires physical device + head-unit test).**
No physical Android 17 phone or factory-fitted head unit was connected in this build environment. Use [docs/TESTING_GUIDE.md](docs/TESTING_GUIDE.md) to run the Phase 0 debug APK on your Android 17 phone connected to the factory head unit and export the diagnostic report.

### 6. Is Fermata Auto's approach reusable?
**No — not cleanly or safely for RoadBrowse.**
Fermata Auto (`AndreyPavlenko/Fermata`, **GPL-3.0**) relies on legacy `com.google.android.apps.auto.sdk.CarActivityService` / `CarActivity` and `WebView`/VLC. On stock unrooted Android 14–17 devices, Google patched the KingInstaller/AAAD installer-spoofing loopholes, so Fermata Auto typically requires **root (Magisk + Zygisk + LSPosed)** or **external hardware proxies (e.g., AAWireless)**. Additionally, GPL-3.0 imposes copyleft obligations if code is reused.

### 7. What is the safest technically feasible route?
1. Keep RoadBrowse's core browser, `ParkedStateHandler`, and `WebView` engine **clean, unrooted, and decoupled** from experimental car projection hacks.
2. Verify on the physical **Android 17 phone + factory head unit** whether `CarLauncherProbeActivity` is filtered out by `gearhead`.
3. If filtered out (expected on stock Android 17), evaluate **external projection hardware** (such as an Android AI Box or developer-mode wireless bridge) rather than compromising the phone app with root/Accessibility/MediaProjection hacks.

### 8. What must be built next?
1. **Physical Head-Unit Verification** using the Phase 0 APK and exporting the diagnostic log.
2. **Phase 1 Core Shell** (only after physical verification confirms the projection path): automotive-optimized dark `WebView` UI with large touch targets, URL bar, back/forward/reload, and strict parked-only gating via `ParkedStateHandler`.

---

## 3. Project Structure Delivered

- `app/src/main/java/com/pratyush/roadbrowse/`
  - `RoadBrowseApplication.kt`
  - `MainActivity.kt`
  - `car/AutoCompatibilityProbe.kt`
  - `car/CarLaunchManager.kt`
  - `car/CarLauncherProbeActivity.kt`
  - `car/ParkedStateHandler.kt`
  - `car/ProjectionStateManager.kt`
  - `browser/BrowserPlaceholder.kt`
  - `diagnostics/DiagnosticLogger.kt`
  - `diagnostics/DiagnosticModels.kt`
  - `ui/theme/` (`Color.kt`, `Theme.kt`, `Type.kt`)
  - `ui/components/DashboardComponents.kt`
  - `ui/diagnostics/DiagnosticLogPanel.kt`
  - `ui/home/RoadBrowseViewModel.kt`
  - `ui/home/DashboardScreen.kt`
- `docs/`
  - [ANDROID_AUTO_RESEARCH.md](docs/ANDROID_AUTO_RESEARCH.md)
  - [INTEGRATION_FINDINGS.md](docs/INTEGRATION_FINDINGS.md)
  - [TESTING_GUIDE.md](docs/TESTING_GUIDE.md)
  - [NEXT_PHASE_RECOMMENDATION.md](docs/NEXT_PHASE_RECOMMENDATION.md)

---

## 4. Known Limitations
- **Physical Head Unit Not Tested Yet:** Head-unit discovery and launch tests are marked `INCONCLUSIVE` until executed on the physical Android 17 device + factory head unit.
- **No Public Parked-State Signal on Android Auto:** `ParkedStateHandler` honestly reports `UNKNOWN` because unprivileged projected apps do not have access to vehicle gear/parking-brake sensors.
- **No Full Browser Features in Phase 0:** Tabs, bookmarks, history, and downloads are intentionally omitted.
