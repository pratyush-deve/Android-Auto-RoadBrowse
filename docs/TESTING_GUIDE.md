# RoadBrowse Phase 0 — Device & Head-Unit Testing Guide

## 1. Prerequisites
- Android phone running **Android 17** (or Android 15+) with USB Debugging enabled.
- Factory-fitted **Android Auto head unit** (wired USB or wireless) or Android Auto Desktop Head Unit (**DHU**) for emulator testing.
- **Important:** Clearly label all test results as either **Emulator / DHU** or **Real Head Unit**. Never treat DHU results as proof of factory head-unit eligibility.

---

## 2. Phone-Only Verification (Disconnected State)
1. Install the debug APK:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
2. Launch **RoadBrowse** on the phone.
3. Verify the **Device Information Card** displays accurate Android version, SDK level, manufacturer, model, Android Auto package status, and app version.
4. Tap **Run All Tests**.
5. Expected baseline on a phone with Android Auto installed (disconnected):
   - `Android Auto Availability`: `PASS` (if `gearhead` is installed) or `UNSUPPORTED`
   - `Android Auto Package Detection`: `PASS` (reports `com.google.android.projection.gearhead` version)
   - `CAR_LAUNCHER Intent Discovery`: `INCONCLUSIVE` (local manifest resolves, but head-unit eligibility is unverified)
   - `APP_BROWSER Intent Discovery`: `INCONCLUSIVE` or `UNSUPPORTED` (local resolution does not grant AA browser eligibility)
   - `Browser Activity Launch Availability`: `INCONCLUSIVE` (phone launch works; AA launch unverified)
   - `WebView Availability`: `PASS` (reports `WebViewCompat` / Chromium package & version)
   - `Android Auto Connection-State Detection`: `PASS` (`CONNECTION_TYPE_NOT_CONNECTED` observed via `CarConnection`)
   - `Projection Lifecycle Observation`: `PASS` (lifecycle & display observer active; parked state `UNKNOWN`)
6. Tap **Open WebView Experiment** to verify the placeholder loads `https://example.com`, displays loading state, shows the WebView version, and handles navigation/errors cleanly.

---

## 3. Factory-Fitted Head Unit Testing (Connected State)
1. Connect the Android 17 phone to the factory head unit via USB (or wireless Android Auto).
2. Keep the vehicle **safely parked** in Park (`P`) with the parking brake engaged.
3. On the phone, open **RoadBrowse** and observe:
   - Header status indicator should transition to **Connected (Projection)**.
   - Run **Android Auto Connection-State Detection** and verify `CONNECTION_TYPE_PROJECTION`.
   - Check **Projection Lifecycle Observation** for any secondary/virtual car display detected via `DisplayManager`.
4. On the **head unit screen**, open the Android Auto app launcher:
   - Check whether **RoadBrowse Probe** (`CarLauncherProbeActivity`) appears in the launcher.
   - If it appears, tap it and observe whether it launches on the head-unit display, and check RoadBrowse's Diagnostic Log Panel for `CarLauncherProbeActivity` lifecycle events (`onCreate`, `onResume`, display ID).
   - If it does **not** appear (expected on unrooted Android 14–17 for sideloaded APKs), record the result as **FAIL / Filtered by Host** in your physical test notes.
5. **Motion / Parked-State Check (if launched):**
   - Do **not** test while driving. Only observe whether the host pauses or obscures the activity if gear state changes in a stationary/safe test environment.
6. Tap **Export Report** in RoadBrowse to save/share the plain-text diagnostic log.
