# RMUL

RMUL is an Android app workspace prototype with an optional live preview of a user-selected app window.

## Current stage: in-app dashboard and live preview

- Lists launchable apps visible in the current Android profile.
- Opens selected apps normally through Android.
- On compatible Android 14+ devices, asks Android for permission to capture a selected app window.
- Displays the resulting live app-window image inside RMUL's dashboard.
- Runs the capture in a foreground service with a visible notification and an in-app stop control.
- Shows the installed Android version and explains unsupported devices before the user tries to start capture.

## Why an older phone may show no permission prompt

Android's single-app-window sharing is supported on Android 14 QPR2 and newer supported builds. On older Android versions, the legacy MediaProjection prompt captures the whole display rather than letting the user select one app window.

RMUL intentionally does **not** launch that older full-display prompt for the embedded dashboard preview: it would capture the RMUL dashboard itself instead of isolating the selected external app. On unsupported Android versions, the preview button is disabled and RMUL explains the limitation. A missing prompt on those devices is expected; RMUL has not requested screen-capture permission.

The OPPO A5s service specifications list Android 8.1 / ColorOS 5.2, but firmware can differ by region and later updates. RMUL now displays the exact Android version and API level installed on the phone.

## Important platform boundary

This is a **live, view-only screen preview**, not an APK virtualization engine.

The selected native app continues running as a normal Android app under Android. RMUL receives a screen image stream through Android MediaProjection. Touches on the preview do not get forwarded into the other app, and the other app's private data remains under its own Android sandbox.

A normal third-party Android app cannot use a public SDK API to load arbitrary third-party APK activities as interactive child views inside its own activity. RMUL does not patch apps, inject into their processes, or bypass integrity/anti-cheat checks.

## Permission behavior

RMUL requests only what this stage needs:

- **Screen capture:** Android's own screen-sharing consent UI appears for each supported preview session. The user chooses what to share and can stop it from Android's screen-sharing controls.
- **Notifications (Android 13+):** requested when starting a supported preview so the foreground preview notification can be visible.
- **Foreground service declarations:** `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PROJECTION` are declared in the manifest as required by Android. They are not runtime permission dialogs.

RMUL does not request microphone, camera, storage, Accessibility, overlay, VPN, or device-admin permissions for the preview feature.

## First-run flow on supported Android versions

1. Install RMUL and open it.
2. Choose an app from **Apps on this phone** to launch it normally.
3. Return to RMUL and tap **Start live app-window preview**.
4. In Android's system screen-sharing prompt, select the app window to preview and approve the session.
5. View the stream in RMUL. The stream is view-only; use Android's app UI to interact with the selected app.
6. Tap **Stop live preview** in RMUL or stop sharing with Android's system indicator.

On Android versions below API 34, RMUL displays the compatibility explanation and does not open the capture prompt.

## Secondary profile setup

The earlier managed-profile provisioning experiment is paused. Some consumer devices and OEM builds reject third-party work-profile provisioning with an administrator/setup error. RMUL does not try to override those platform restrictions.

## Build

Requirements: Android SDK Platform 35, JDK 17, and Gradle 8.9.

    gradle assembleDebug

Output: `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions builds the app on pushes and pull requests. Release builds in this alpha are debug-signed for testing; production distribution will require a stable release-signing key and device testing.

## Compatibility and limitations

- Embedded single-app-window capture requires Android 14 QPR2 or newer supported firmware.
- Older Android versions can expose only whole-display projection; RMUL disables embedded preview there to avoid capturing its own dashboard.
- The user must approve every capture session.
- Android can stop capture if the user stops sharing, locks the device, starts another projection, or the process is killed.
- Some apps may block screen capture; protected content may appear blank.
- The preview is not interactive and does not create a second app instance.
- Real-device testing is required across Android versions and OEMs. CI compilation does not prove every OEM screen-capture flow works.

## Platform references

- https://developer.android.com/about/versions/14/features/app-screen-sharing
- https://developer.android.com/media/grow/media-projection
- https://developer.android.com/develop/background-work/services/fgs/service-types
- https://developer.android.com/reference/android/content/pm/LauncherApps
