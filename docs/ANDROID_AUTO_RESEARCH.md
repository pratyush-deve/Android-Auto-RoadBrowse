# Android Auto Research — RoadBrowse Phase 0

## 1. Executive Summary

RoadBrowse aims to provide a personal-use web browser on a factory-fitted Android Auto head unit **exclusively while the vehicle is parked**. Before building any browser UI, Phase 0 investigates official Google Android for Cars documentation and the existing open-source Android Auto workaround ecosystem to establish what is technically possible on an **Android 17 (API 37)** test phone.

**Key Finding:** On **Android Auto** (phone projection via `com.google.android.projection.gearhead`), general-purpose web browsers and arbitrary `WebView` activities are **not** officially supported for unvetted/sideloaded apps. While Google introduced **Parked Apps** on Android 15+ (supporting Games, and documenting Parked Browser guidelines primarily for **Android Automotive OS**), Android Auto's host enforces strict package-provenance (Play Store installer) checks, category vetting, and driver-distraction policies.

---

## 2. Android Automotive OS (AAOS) vs. Android Auto

| Dimension | Android Automotive OS (AAOS) | Android Auto (Projected) |
| :--- | :--- | :--- |
| **Execution Environment** | Runs natively on the car's infotainment hardware | Runs on the user's Android phone and projects to the head unit |
| **Host Package** | System / OEM Car Launcher | `com.google.android.projection.gearhead` |
| **Web Browser Support** | Supported (Beta / Parked App category using `APP_BROWSER`) | **Unsupported** for general browsers; Parked Apps on Android 15+ primarily support Games |
| **WebView in Regular Apps** | Restricted to auxiliary flows (sign-in, legal/ToS) with external close affordance | Prohibited in standard `CarAppLibrary` templates |
| **Manifest Category** | `APP_BROWSER` (do **not** include `CAR_LAUNCHER`) | `CAR_LAUNCHER` (Android 15+ parked apps; subject to host & Play vetting) |

---

## 3. Official Android Auto App Categories & Mechanisms

### 3.1 Standard Template-Based Categories (`androidx.car.app`)
Official Android Auto apps use the **Jetpack Car App Library** (`androidx.car.app:app:1.7.0+`) or `MediaBrowserService` / Messaging APIs:
- **Media** (audio only)
- **Messaging**
- **Navigation / Point of Interest (POI) / Weather / IoT**

These categories render strictly through host-controlled templates (`ListTemplate`, `PaneTemplate`, `GridTemplate`, `NavigationTemplate`). They **cannot** embed a `WebView` or render arbitrary Compose/View hierarchies.

### 3.2 Parked Apps (`CAR_LAUNCHER` and `APP_BROWSER`)
Starting with Android 15, Google documented **Parked Apps** to allow traditional mobile/tablet-style activities on car screens while stationary:
- **`android.intent.category.CAR_LAUNCHER`**: Declared in an exported activity's `<intent-filter>` alongside `ACTION_MAIN` to signal Android Auto parked-app support.
- **`android.intent.category.APP_BROWSER`**: Standard Android browser category used for parked browser apps (primarily targeting AAOS).
- **`android:appCategory`**: Must match a supported category (e.g., `game` or `video`).

**Critical Limitation:** Declaring `CAR_LAUNCHER` or `APP_BROWSER` in `AndroidManifest.xml` does **not** make an app eligible on Android Auto. The Android Auto host (`gearhead`) performs server-side/Play-Store allowlisting, installer-source verification (blocking sideloaded APKs since Android 14), and category enforcement.

### 3.3 `CarConnection` API (`androidx.car.app.connection.CarConnection`)
The legitimate, public API for observing car projection state without spoofing or private APIs:
- `CONNECTION_TYPE_NOT_CONNECTED` (0): Phone is not connected to a car.
- `CONNECTION_TYPE_PROJECTION` (1): Phone is actively projecting to **Android Auto**.
- `CONNECTION_TYPE_NATIVE` (2): App is running natively on **Android Automotive OS**.

Combined with `DisplayManager`, an app can detect whether it is rendering on `Display.DEFAULT_DISPLAY` or a secondary/virtual car display.

---

## 4. The Five Distinct Compatibility Conditions

A common pitfall in Android Auto development is conflating local Android manifest resolution with actual head-unit usability. RoadBrowse Phase 0 strictly separates these five conditions:

1. **Installed**: The APK is installed on the phone (`PackageManager.getPackageInfo`).
2. **Discoverable**: The app declares `CAR_LAUNCHER`, `APP_BROWSER`, or `CarAppService` in `AndroidManifest.xml` and resolves via local `PackageManager` queries.
3. **Eligible for Android Auto**: The Android Auto host (`com.google.android.projection.gearhead`) accepts the app after checking installer provenance, Play Store allowlist/review status, app category, and OS version.
4. **Launchable**: Android Auto's car launcher displays the app icon on the head unit and successfully starts the target activity on the car virtual display.
5. **Usable on the Head Unit**: The activity renders cleanly at the head unit's DPI/aspect ratio, handles touchscreen/rotary input, respects system bar insets, and pauses/locks immediately when the vehicle shifts out of Park.

**Probe Rule:** Local intent resolution (`PackageManager.queryIntentActivities`) only verifies Condition 2 (**Discoverable**). It **never** proves Conditions 3, 4, or 5.

---

## 5. Android 14–17 Compatibility & Restrictions

- **Installer Provenance Enforcement (Android 14+):** `com.google.android.projection.gearhead` checks `InstallSourceInfo` (`PackageManager.getInstallSourceInfo`). Apps not installed by Google Play Store (`com.android.vending`) are filtered out of the Android Auto launcher, even if "Unknown sources" is enabled in Android Auto Developer Settings.
- **Android 17 (API 37) Target:** RoadBrowse targets SDK 37 (`compileSdk = 37`, `targetSdk = 37`, `minSdk = 26`), ensuring full compliance with modern background activity launch restrictions, `PackageManager` visibility (`<queries>`), and `WebView` security defaults.
