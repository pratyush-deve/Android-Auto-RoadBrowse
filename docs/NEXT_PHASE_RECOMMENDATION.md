# Next Phase Recommendation — RoadBrowse Phase 1

## 1. Summary of Phase 0 Findings
- **Official Android Auto (`gearhead`):** Does **not** support general-purpose sideloaded web browsers or arbitrary `WebView` activities on projected Android Auto. `CAR_LAUNCHER` is restricted to vetted parked-app categories (primarily Games on Android 15+) and Play Store installer provenance (`com.android.vending`) on Android 14+.
- **Legacy Workarounds (Fermata Auto / CarStream / Screen2Auto):** Broken on stock, unrooted Android 14–17 devices due to Google's installer-provenance and signature enforcement.

## 2. Recommended Phase 1 Architecture

Before writing full browser features (tabs, bookmarks, history, downloads), execute the **Physical Head-Unit Verification** using the Phase 0 APK:

### Scenario A: `CarLauncherProbeActivity` is filtered out by `gearhead` (Most Likely on Stock Android 17)
1. **Do not** attempt root/LSPosed or Accessibility/MediaProjection hacks inside RoadBrowse itself.
2. **Recommended Path:**
   - **Option 1 (Cleanest Software Architecture):** Build RoadBrowse's core browser (`WebView` + automotive-optimized dark UI + parked-state abstraction) as a clean, standalone Android app first, and evaluate **external projection hardware** (e.g., an Android-based AI Box / CarPlay-to-Android head-unit adapter or AAWireless developer-mode bridge) if the factory head unit blocks sideloaded `CAR_LAUNCHER` apps.
   - **Option 2 (Developer/DHU Testing):** Continue validating automotive UX (large touch targets, landscape layout, insets, parked-state gating) using the Android Auto **Desktop Head Unit (DHU)** or a secondary display while keeping the app Play-policy-clean.

### Scenario B: `CarLauncherProbeActivity` is discovered and launched on the head unit
1. Record the exact display ID, DPI, inset behavior, and lifecycle events from `DiagnosticLogger`.
2. Proceed to Phase 1:
   - Harden `ParkedStateHandler` with display-ID tracking + host lifecycle pause detection.
   - Build the minimal automotive-grade `WebView` shell (large touch targets, URL bar, back/forward/reload, parked-only lock screen).

## 3. Immediate Next Steps
1. Run the Phase 0 debug APK on the **Android 17 phone** connected to the **factory-fitted head unit**.
2. Export the diagnostic report from the app.
3. Confirm Scenario A vs. Scenario B before implementing Phase 1 browser features.
