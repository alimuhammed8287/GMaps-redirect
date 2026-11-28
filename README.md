# Snap to Maps

Android screenshot-to-navigation app, with an older web prototype at the repository root.

## Android 1.5

[Download the signed v1.5 APK from GitHub](https://github.com/alimuhammed8287/GMaps-redirect/releases/download/v1.5/snap-to-maps-v1.5.apk). Install over v1.3/v1.4; the permanent signing key is unchanged. This is a pre-release for Redmi Note 12 5G / Android 14 testing.

Includes address landmark/control-word fixes and ride/footer/banner support, optional route review and weak-text confirmation, Quick Settings current-screen capture, user-confirmed named entrance pins from shared Maps links, edit/retry and single-attempt export, silent debug logs/feedback, and experimental nearby-landmark lookup. See the [implemented scope and validation](docs/navigation-improvements.md).

[Verified build 46032494540](https://github.com/alimuhammed8287/GMaps-redirect/actions/runs/46032494540) passed 82 JVM tests, four Python calibration-math tests, Android compilation, lint (0 errors / 18 warnings), release signing and actual APK inspection of 26 production classes/components. Downloaded APK hash and v1/v2 signatures were rechecked locally. **Physical-device/emulator tests remain pending. Automatic screenshot-to-drop-GPS navigation is not enabled.** Geocoder results are unverified references, not proven pin anchors.

Next device check: enable capture access, add Scan this screen to Quick Settings, keep a live Rapido address visible and trigger the tile. Check Bike mode and final destination; answer feedback on return and export the selected attempt if it fails.

## Android 1.4

[Download the signed v1.4 APK from GitHub](https://github.com/alimuhammed8287/GMaps-redirect/releases/download/v1.4/snap-to-maps-v1.4.apk). Install over v1.3; the signing key is unchanged.

This pre-release addresses the second launcher opening the ride app without completing the Maps handoff: capture tolerates brief window transitions, extracted addresses are saved before handoff, a dedicated internal activity opens Maps, and older scan requests cannot take over a newer scan. The status distinguishes observed Maps opening from an unconfirmed handoff and includes screenshot error codes. Bike/Car, screenshot sharing and normal history access remain available.

[Build 41664840887](https://github.com/alimuhammed8287/GMaps-redirect/actions/runs/41664840887) passed 24 regression tests, lint (0 errors, 8 warnings), release compilation, APK contents and permanent signature checks. The downloaded APK hash/signature were rechecked locally. **No physical-device or emulator integration test has run**; Redmi background-launch restrictions may still affect automatic opening. See [capture fix validation](docs/capture-handoff-fix.md).

Recommended device check: leave a live ride address visible and trigger Scan to Maps five times. Check automatic Maps opening, Bike mode and history; if an attempt fails, read the status in the normal app.

## Android 1.3 (previous release)

[Download the signed APK from GitHub](https://github.com/alimuhammed8287/GMaps-redirect/releases/download/v1.3/snap-to-maps-v1.3.apk). This is a pre-release for Redmi Note 12 5G / Android 14 testing. Compilation, all 10 address-selection tests, lint (0 errors, 8 warnings), release contents, and the permanent signing identity are verified. Physical-device and emulator testing remain pending.

- Share **one screenshot** from the screenshot toolbar or gallery to **Snap to Maps**. A translucent receiver reads the bottom address, saves it in history, and opens Google Maps without showing the settings/history screen.
- **Bike / Car** is remembered. Bike means motorized two-wheeler, and is the default. Screenshot shares, capture shortcuts, and history use this setting. A running scan keeps the mode selected when it began.
- OCR reads the lower half of the image, uses text positions to select the connected address block above the ride button, removes short passenger headings, and preserves wrapped address words. It does not infer coordinates from the map pin.
- History retains the existing last-50 destinations, favorites, removal, and CSV export. Both scan entry points use the same history store. Screenshots are discarded, not attached to history.
- **Scan to Maps** is a separate capture activity. **Show additional Scan to Maps icon** enables or hides only its launcher alias; the normal app icon continues to open settings/history.
- Choose a **ride app** in settings. The drawer icon brings that app's existing task forward, waits for its window to be visible, then captures and scans. It does not tap through the ride app or restore a dismissed trip.
- A gesture/automation app can launch the capture activity while the ride app is visible. That route captures the visible app instead of switching to the configured drawer target.

## Set up the capture shortcut

1. Open Snap to Maps and select Bike or Car.
2. Choose the ride app that the optional drawer icon should open.
3. Tap **Set up screen capture**, read the disclosure, and enable **Snap to Maps capture** in Android Accessibility settings.
4. Optionally enable the additional drawer icon.
5. Leave the ride address card visible before triggering capture.

On some sideloaded installations, Android requires **App info → menu → Allow restricted settings** before enabling the Accessibility service.

Sharing a screenshot needs no Accessibility access. Screen capture requires Android 11+. On Android 14+ it captures the intended app window, avoiding accessibility overlays. On Android 11–13 it uses display capture and requires the source app to be full screen. Protected windows cannot be captured.

Capture activity for gesture apps:

- Package: `com.snapmaps.app`
- Activity: `com.snapmaps.app.CaptureActivity`
- Optional action on an explicit component intent: `com.snapmaps.app.action.SCAN_TO_MAPS`
- Optional drawer alias: `com.snapmaps.app.CaptureLauncher`

Gesture apps should use the explicit activity component above. The activity has no launcher intent filter, so it remains callable while its drawer alias is hidden, including from tools that send explicit MAIN intents.

The Accessibility service is idle unless the user invokes capture. It uses window information to check which app is visible. It does not click, scroll, or continuously capture the screen. Leaving the source app, changing its window, locking the phone, or disabling the service cancels the pending capture. Only one scan can run at a time across sharing, the in-app image picker, and capture.

## Recognition and Maps behavior

Bundled ML Kit handles English on-device. Tesseract remains the fallback for English/Kannada, downloading its language models on first use. Model downloads need internet access; the screenshot itself is not uploaded.

Layouts similar to the supplied ride screenshots are the target. Unreadable, unrelated, or incomplete bottom cards can fail recognition; the app reports the failure rather than opening arbitrary nearby map labels. The in-app image picker leaves the detected text editable before opening Maps.

Google Maps receives `travelmode=two-wheeler` or `travelmode=driving` and `dir_action=navigate`. Maps may show a route preview if it cannot determine the current location or if navigation is unavailable. Two-wheeler coverage depends on the region. If Google Maps is absent, the app falls back to an available browser.

References: [Maps URLs](https://developers.google.com/maps/documentation/urls/get-started), [Android screenshot API](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService), [launcher aliases](https://developer.android.com/guide/topics/manifest/activity-alias-element).

## Validation and build

See [the 1.3 validation record and device checklist](docs/validation-1.3.md). The successful [GitHub build](https://github.com/alimuhammed8287/GMaps-redirect/actions/runs/41402186046) contains the signed APK and validation reports. These automated checks do not replace device testing.

The Android project is in `android/`. For future builds, after explicit build approval, run:

```
gradle --no-daemon -p android :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

The existing GitHub workflow builds on Android-related pushes to **main**, or manual dispatch. The feature branch does not automatically build. Download published artifacts from the GitHub Actions run.

The workflow requires the four permanent signing secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD`. It no longer generates a temporary key. The public certificate SHA-256 is pinned in `android/release-signing-certificate.sha256`, and the finished APK is checked against that identity. Private keys and passwords are never committed.

Older APKs were signed with temporary keys. Installing 1.3 over one of those APKs may be rejected by Android. Export old history before uninstalling: uninstalling removes app data, and CSV export is a backup for reference, not an import/restore feature. Future releases signed with the permanent key can update-install over 1.3 and retain history.

## Web prototype

The root `index.html`, `sw.js`, and web manifest remain the earlier PWA prototype with a separate last-30 history. The Android capture activity, mode selector, and new address reader are native features. A local file preview is not an installable Android APK or share target.
