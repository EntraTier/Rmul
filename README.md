# RMUL

RMUL is an Android profile-aware app launcher prototype. It uses Android's supported user/profile separation rather than loading other apps inside RMUL's own process.

## MVP scope

- Detects whether the device advertises managed-user support.
- Starts Android's managed-profile provisioning UI.
- Registers RMUL as a profile-owner receiver for a profile provisioned through that flow.
- Lists launchable apps from profiles exposed by Android's LauncherApps API.
- Launches apps in the selected accessible profile.
- Offers a profile-specific app-market shortcut when Android exposes one.

## Isolation model

Android installs an app separately for each user/profile. Its private app data and permissions are scoped by Android. Install the desired app independently in each profile using that profile's app store or Android's supported installation UI. RMUL does not copy private app data, credentials, or account state between profiles.

## Requirements

- Android device with managed-user/work-profile support.
- Android 8.0 (API 26) or newer.
- Android Studio or Gradle with JDK 17 and Android SDK Platform 35.

Managed-profile provisioning is controlled by Android and may be unavailable on some devices, OEM builds, or already-managed devices. RMUL cannot force the OS to create a profile.

## Build

    gradle assembleDebug

The debug APK is generated at:

    app/build/outputs/apk/debug/app-debug.apk

GitHub Actions builds the debug APK on pushes and pull requests.

## First-run flow

1. Install and open RMUL in the personal profile.
2. Select **Set up secondary profile** and complete Android's system provisioning flow.
3. Return to RMUL and refresh the app list.
4. Open the secondary profile's app store and install apps independently.
5. Launch either installation from RMUL when Android exposes that profile.

If provisioning is rejected, use the device's supported work-profile or app-cloning feature. Some consumer devices do not allow third-party DPC provisioning.

## Compatibility and limitations

- This is a profile manager, not an APK virtualization engine. It does not inject, patch, repackage, or modify third-party apps.
- Apps with integrity, anti-cheat, DRM, account, or service requirements may refuse to run in a secondary profile. RMUL does not attempt to work around those checks.
- Google sign-in and Play services depend on the OS image and how the secondary profile is provisioned. RMUL does not bundle Google Play services.
- Android controls process scheduling, memory pressure, and background execution. RMUL cannot guarantee that two game sessions stay active simultaneously and does not use hidden APIs or keep-alive loops to fight the OS.
- The app list is limited to launchable activities returned by Android's public LauncherApps API.
- Real-device testing is required across Android versions and OEMs. This scaffold has not yet been verified on physical devices.

## Platform references

- https://developer.android.com/work/dpc/build-dpc
- https://developer.android.com/reference/android/app/admin/DevicePolicyManager
- https://developer.android.com/reference/android/content/pm/LauncherApps
