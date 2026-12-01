# Integration Findings — Approach A vs. Approach B

## 1. Approach A: Official Android Auto Integration

### Investigated Mechanisms
1. **`androidx.car.app` (`CarConnection`)**:
   - **Status:** Supported and reliable.
   - **Capability:** Accurately reports `CONNECTION_TYPE_NOT_CONNECTED`, `CONNECTION_TYPE_PROJECTION`, and `CONNECTION_TYPE_NATIVE` via public Jetpack APIs.
   - **Limitation:** Connection observation only; does not grant UI projection privileges for arbitrary activities.
2. **`CAR_LAUNCHER` Intent Category**:
   - **Status:** Documented for Android 15+ parked apps (primarily games).
   - **Experiment in RoadBrowse:** Isolated `CarLauncherProbeActivity` registered with `android.intent.category.CAR_LAUNCHER` (without spoofing `appCategory="game"` or `MediaBrowserService`).
   - **Limitation:** Sideloaded debug APKs without Play Store installer provenance (`com.android.vending`) and without Play Store parked-app approval are expected to be filtered out by `com.google.android.projection.gearhead` on Android 14–17. Physical head-unit verification is required to confirm exact behavior on the user's Android 17 device.
3. **`APP_BROWSER` Intent Category**:
   - **Status:** Standard Android browser category; used by AAOS parked browsers.
   - **Limitation:** Not supported for launching arbitrary sideloaded browsers on projected Android Auto.

---

## 2. Approach B: Existing Open-Source Workaround Ecosystem

### Candidate Projects Analyzed
- **Fermata Auto** (`AndreyPavlenko/Fermata`) — **GPL-3.0**
  - **Architecture:** Uses legacy `com.google.android.apps.auto.sdk.CarActivityService` and `CarActivity` (`MainCarActivity`) with a custom `WebView` + VLC/ExoPlayer media engine, plus Fermata Mirror / Fermata FS variants.
  - **Android 14–17 Reality:** Legacy `CarActivityService` and KingInstaller/AAAD installer-spoofing no longer bypass `gearhead` checks on unrooted Android 14+ devices. Requires **root (Magisk + Zygisk + LSPosed)** or **hardware proxy dongles (AAWireless dev mode / `aa-proxy-rs`)**.
- **CarStream / Screen2Auto**
  - **Architecture:** CarStream uses embedded WebView; Screen2Auto uses `MediaProjection` virtual display capture + `AccessibilityService` touch injection.
  - **Limitation:** Same Android 14+ launcher visibility block without root or hardware proxy; `AccessibilityService` + `MediaProjection` introduces high fragility and security surface.
- **AAAD / KingInstaller**
  - **Architecture:** Sideloading wrappers that previously spoofed Play Store installer metadata.
  - **Limitation:** Patched by Android 14+ package manager & `gearhead` verification.

---

## 3. Comparison Matrix

| Criterion | Official (`CarConnection` + `CAR_LAUNCHER` Probe) | Fermata Auto (`CarActivityService`) | Screen2Auto (`MediaProjection` + Accessibility) | Hardware Proxy (e.g., AAWireless / `aa-proxy-rs`) |
| :--- | :--- | :--- | :--- | :--- |
| **Technical Feasibility (Unrooted Android 17)** | High for diagnostics; **Low** for unvetted browser launch | **Low** (blocked by `gearhead` without root) | **Low** (blocked by `gearhead` without root) | **Medium** (requires external dongle/proxy) |
| **Maintenance Burden** | Low (standard Jetpack & Android APIs) | High (relies on legacy/reverse-engineered SDKs) | High (breaks across Android OS & AA updates) | Medium (depends on dongle firmware/AA protocol) |
| **Android 14–17 Compatibility** | Full API compatibility | Broken on stock unrooted Android 14+ | Broken on stock unrooted Android 14+ | Partial (varies by head unit & firmware) |
| **Security & Safety** | High (no root, no accessibility injection, no SSL bypass) | Low-Medium (GPL-3.0; root/LSPosed required on modern Android) | Low (requires Accessibility + MediaProjection) | Medium (intercepts projection channel) |
| **Development Effort** | Low | High (must maintain legacy car SDK bindings) | High | Medium |
| **Suitability for RoadBrowse** | **Primary Phase 0 baseline** (safe, honest diagnostics) | **Not recommended** for direct code reuse | **Not recommended** | **Evaluate only if official path is blocked on physical HU** |

---

## 4. Key Architectural Decision

RoadBrowse **will not** copy Fermata Auto's GPL-3.0 code, legacy `CarActivityService` hacks, or root/Accessibility bypasses in Phase 0. Instead, Phase 0 establishes a clean, isolated probe and verified `WebView` foundation, and documents the exact physical head-unit test procedure to determine what the user's Android 17 phone + factory head unit actually permits.
