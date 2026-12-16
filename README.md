# RMUL

RMUL is an Android app workspace prototype with an optional live preview of a user-selected app window.

## Current stage: in-app dashboard and live preview

The first stage is focused on a useful dashboard that runs directly on the phone:

- Lists launchable apps visible in the current Android profile.
- Opens selected apps normally through Android.
- On Android 14 (API 34) and newer, asks Android for permission to capture a selected app window.
- Displays the resulting live app-window image inside RMUL's dashboard.
- Runs the capture in a foreground service with a visible notification and an in-app stop control.
- Handles Android/user cancellation and releases capture resources.

## Important platform boundary

This is a **live, view-only screen preview**, not an APK virtualization engine.

The selected native app continues running as a normal Android app under Android. RMUL receives a screen image stream through Android MediaProjection. Touches on the preview do not get forwarded into the other app, and the other app's private data remains under its own Android sandbox.

A normal third-party Android app cannot use a public SDK API to load arbitrary third-party APK activities as interactive child views inside its own activity. True local in-app virtualization would require a substantially different architecture and may be incompatible with platform security, app integrity, Google services, and individual app terms. RMUL does not patch apps, inject into their processes, or bypass integrity/anti-cheat checks.

On Android versions below 14, the capture flow only provides full-display capture. RMUL intentionally disables the embedded preview on those versions to avoid capturing its own dashboard recursively.

## Permission behavior

RMUL requests only what this stage needs:

- **Screen capture:** Android's own screen-sharing consent UI appears for every preview session. The user chooses what to share and can stop it from Android's screen-sharing controls.
- **Notifications (Android 13+):** requested when starting a preview so the foreground preview notification can be visible. If denied, the app still attempts to continue after the separate Android screen-capture consent.
- **Foreground service declarations:** `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PROJECTION` are declared in the manifest as required by Android. They are not runtime permission dialogs.

RMUL does not request microphone, camera, storage, accessibility, overlay, VPN, or device-admin permissions for the preview feature.

## First-run flow

1. Install RMUL and open it.
2. Choose an app from **Apps on this phone** to launch it normally.
3. Return to RMUL and tap **Start live preview**.
4. In Android's system screen-sharing prompt, select the app window to preview and approve the session.
5. View the stream in RMUL. The stream is view-only; use Android's app UI to interact with the selected app.
6. Tap **Stop live preview** in RMUL or stop sharing with Android's system indicator.

## Secondary profile setup

The earlier managed-profile provisioning experiment is paused in this stage. Some consumer devices and OEM builds reject third-party work-profile provisioning with an administrator/setup error. RMUL does not try to override those platform restrictions. Profile support can be revisited after the dashboard and preview stage is tested.

## Build

Requirements:

- Android SDK Platform 35
- JDK 17
- Gradle 8.9

Build a debug APK:

    gradle assembleDebug

Output:

    app/build/outputs/apk/debug/app-debug.apk

GitHub Actions builds the app on pushes and pull requests. Release builds in this alpha are debug-signed for testing; production distribution will require a stable release-signing key and device testing.

## Compatibility and limitations

- Embedded app-window capture requires Android 14 (API 34) or newer.
- The user must approve every capture session.
- Android can stop capture if the user stops sharing, locks the device, starts another projection, or the process is terminated.
- Some apps may block screen capture; protected content may appear blank.
- The preview is not interactive and does not create a second app instance.
- The app list is limited to launchable activities visible to RMUL through Android's public launcher APIs.
- Real-device testing is required across Android versions and OEMs. Emulator/CI compilation does not prove every OEM screen-capture flow works.

## Platform references

- MediaProjection: https://developer.android.com/media/grow/media-projection
- MediaProjectionManager: https://developer.android.com/reference/android/media/projection/MediaProjectionManager
- Foreground service types: https://developer.android.com/develop/background-work/services/fgs/service-types
- LauncherApps: https://developer.android.com/reference/android/content/pm/LauncherApps
