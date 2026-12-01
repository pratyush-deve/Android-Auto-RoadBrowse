# RoadBrowse — Phase 0.9: Parked Game Category Compatibility Experiment

**Objective:** Test whether declaring `android:appCategory="game"` alongside `android.intent.category.CAR_LAUNCHER` in an isolated experimental APK (`:parked-game-experiment`) changes Android Auto launcher discovery or browser rendering on **Android 17 (API 37)** / **`gearhead 18.1.664444-release`**.

> **Disclaimer:** This is an isolated technical experiment only. It does not claim that RoadBrowse is a game or eligible for Android Auto distribution.

---

## 1. Preserved Modules & Isolated Artifact

- `:app`, `:webview-experiment`, and `:browser-experiment`: **Unchanged**.
- Phase 0 – 0.8 reports: **Preserved**.
- New isolated module: `:parked-game-experiment` (`com.pratyush.roadbrowse.gameexp`)
  - Debug APK: `parked-game-experiment/build/outputs/apk/debug/parked-game-experiment-debug.apk`
  - Single Activity: `ParkedGameBrowserActivity` hosting `AutomotiveBrowserScreen` + embedded `WebView` directly in the same Activity.

---

## 2. Manifest Diff vs. Phase 0.7 (`:browser-experiment`)

| Attribute / Element | Phase 0.7 (`:browser-experiment`) | Phase 0.9 (`:parked-game-experiment`) |
| :--- | :--- | :--- |
| **`applicationId` / `namespace`** | `com.pratyush.roadbrowse.browserexp` | `com.pratyush.roadbrowse.gameexp` |
| **`android:appCategory`** | *(Omitted / undefined)* | **`android:appCategory="game"`** |
| **Activity structure** | Two entries (`BrowserExperimentActivity` with `LAUNCHER`, `CarBrowserLauncherActivity` with `CAR_LAUNCHER`) | Single activity (`ParkedGameBrowserActivity`) with both `LAUNCHER` and `CAR_LAUNCHER` |
| **Installer provenance** | Sideloaded (`com.android.shell`, `installerPackageName=null`) | Sideloaded (`com.android.shell`, `installerPackageName=null`) — **never spoofed** |

---

## 3. Verification Matrix

| Check | Status | Notes |
| :--- | :--- | :--- |
| **Debug APK build (`:parked-game-experiment:assembleDebug`)** | **PASS** | `BUILD SUCCESSFUL in 16s`, targets API 37 (`minSdk = 26`). |
| **Installed on `OPPO CPH2519` (Android 17, API 37)** | **Verified via ADB** | `com.pratyush.roadbrowse.gameexp` installed with `CAR_LAUNCHER` and `appCategory="game"`. |
| **1. Appears in Android Auto launcher (DHU / Factory HU)** | **Pending user DHU / HU check** | Reopen DHU (with Head Unit Server running) and check the app grid for **RoadBrowse Game Exp**. |
| **2–6. Icon tap, HU display, WebView render, touch, host termination** | **Pending user DHU / HU check** | If `gearhead 18.1` still filters it out due to `installerPackageName=null` (no Play Store provenance), record as **Host-rejected (sideloaded)**; if it launches, record whether `WebView` renders and touch works. |

---

## 4. How to Test Right Now on Your Connected DHU

1. Ensure **Head unit server** is running on your OPPO phone.
2. In Android Studio's Git Bash terminal:
   ```bash
   "$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" -s ZL7PIVEEAQKN9HBI forward tcp:5277 tcp:5277
   "$LOCALAPPDATA/Android/Sdk/extras/google/auto/desktop-head-unit.exe"
   ```
3. Open the **App Launcher grid** in the DHU window and check whether **RoadBrowse Game Exp** appears.
4. *(Optional)* Also test on your physical factory head unit while safely parked.
5. Report what you observe (whether **RoadBrowse Game Exp** appears in the grid, and if so, whether tapping it renders the embedded `WebView`).
