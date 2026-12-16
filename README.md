# RMUL

RMUL is an Android managed-work-profile launcher prototype with an optional live, view-only app-window preview. It uses Android's public Device Policy Controller (DPC) and LauncherApps APIs; it is not an APK virtualization engine.

## Secondary work-profile setup

The dashboard now checks the device before showing **Set up secondary profile**:

- Android must expose FEATURE_MANAGED_USERS.
- Android must report isProvisioningAllowed(ACTION_PROVISION_MANAGED_PROFILE).
- The system provisioning activity must be present.
- RMUL must not already be the profile owner or device owner, and an accessible secondary profile must not already exist.
- Device-admin restrictions are checked before attempting provisioning.

When a check fails, RMUL shows a status message instead of silently doing nothing or repeatedly launching a flow the device rejects. If the phone's manufacturer blocks third-party profile owners, use the phone's built-in **Dual Apps**, **App Cloner**, or **Work Profile** feature if it provides one. Those OEM features are not the same as Android's public managed-profile provisioning API.

The Android system setup screen remains responsible for deciding whether the device actually accepts RMUL as profile owner. A successful activity result only confirms the synchronous part of provisioning; Android may still reject or roll back the later setup.

### Provisioning implementation

- The managed-profile intent carries the admin receiver as a ComponentName Parcelable.
- ProvisioningModeActivity handles ACTION_GET_PROVISIONING_MODE and returns PROVISIONING_MODE_MANAGED_PROFILE with RESULT_OK when that mode is allowed.
- The same small activity reports policy compliance for RMUL's empty policy set.
- RmulAdminReceiver handles ACTION_PROFILE_PROVISIONING_COMPLETE, calls setProfileEnabled(), and tries to open the RMUL copy inside the new profile.
- device_admin.xml declares an empty policy set. RMUL does not request wipe, lock, or camera policies.

Android copies the DPC app into the new work profile during provisioning and sets that copy as profile owner. The profile-owner RMUL instance lists and launches only its own profile's apps. The personal-profile copy lists its own apps and any associated profiles Android exposes through LauncherApps.getProfiles(). If Android denies a cross-profile launch with SecurityException, RMUL tells the user to open the app from that profile's own drawer.

## Installing Roblox in the work profile

Open RMUL from the **work-profile app drawer** after profile setup. That copy has an **Install Roblox in this profile** shortcut. It opens the work profile's app store; install Roblox there as a separate app installation.

- A managed Google Play account or other Play Store account configured in the work profile may be required.
- If the app-market shortcut is unavailable, add/enable a managed Google Play account in the work profile and use its Play Store.
- RMUL does not bundle Google Play services, copy personal logins, move Roblox app data, or silently install an APK.
- Once installed, Roblox appears in the work-profile RMUL app list and the work-profile copy owns **Open** for that app.

A work profile is a separate Android user space. It does not run two Roblox clients inside one Android user, and Android or Roblox can still stop a process. RMUL cannot guarantee that Roblox stays alive 24/7.

## Seeing Roblox inside RMUL

On Android 14 QPR2 or newer supported firmware, launch Roblox from the work-profile RMUL copy, return to that same RMUL copy, and start **Live app-window preview**. In Android's system sharing chooser, select the Roblox window. Android reports whether that selected window is currently visible. RMUL does not claim a live picture merely because a capture session exists. When RMUL fully covers Roblox, Android may mark the selected window invisible and stop providing useful frames. When you switch to Roblox, Android may destroy RMUL's dashboard SurfaceView, leaving the background capture service without a view to draw into. Therefore a normal full-screen dashboard cannot simultaneously show Roblox while Roblox is covered by RMUL. A future picture-in-picture or other supported overlay presentation is needed for simultaneous viewing.

The preview is read-only: touches in RMUL are not forwarded into Roblox. The user must approve each screen-capture session. RMUL reports selected-window visibility separately from capture-session state, and a stopped capture service can accept a fresh session without requiring the user to swipe RMUL away. RMUL runs capture in a foreground service with an ongoing notification, so the approved session can continue while the user switches to Roblox; returning to RMUL reattaches the dashboard to the running service. The preview uses Android's captured-window resize callback to match the selected app's actual dimensions. Some firmware or apps may prevent sharing, and Android can still stop the service or captured app. On Android versions below API 34, RMUL disables app-window preview because legacy MediaProjection captures the whole display rather than selecting an individual app window.

The OPPO A5s commonly shipped with Android 8.1 / ColorOS 5.2 (API 27), which does not support Android's app-window sharing flow. It may also block third-party work-profile provisioning. RMUL will show the actual Android version/API and the specific compatibility check that failed; device firmware can differ.

## Instrumentation tests and device verification

GitHub Actions runs Android instrumentation tests for:

1. The provisioning intent's component extra is a real ComponentName Parcelable.
2. The GET_PROVISIONING_MODE result selects managed-profile mode and returns RESULT_OK when allowed.
3. The result is canceled if Android does not allow managed-profile mode.

These tests verify the provisioning contract, not the OEM setup experience. The following checks still require an Android device or emulator:

| Test environment | Expected result |
| --- | --- |
| Android 12+ emulator with managed-profile support | System setup completes, the second profile appears, and an app installed there opens from the profile-owner RMUL copy. |
| Phone that refuses third-party DPC/profile owners | Setup is hidden or the system rejects it; RMUL explains the reason and recommends the phone's built-in feature. |
| RMUL already profile owner | No second provisioning attempt; this copy lists only its own profile's apps. |
| Android 14 QPR2+ device | User-approved app-window preview can show the Roblox window if the OS and app allow capture. |

No physical-device provisioning pass is claimed until these steps have been completed on the target phone.

## Build

Requirements: Android SDK Platform 35, JDK 17, and Gradle 8.9.

    gradle assembleDebug

Output: app/build/outputs/apk/debug/app-debug.apk.

GitHub Actions builds the debug APK and runs instrumentation tests on an Android emulator. Release APKs in this alpha are debug-signed for testing; production distribution needs a stable release-signing key.

## Platform references

- https://developer.android.com/work/dpc/build-dpc
- https://developer.android.com/reference/android/app/admin/DevicePolicyManager
- https://developer.android.com/reference/android/app/admin/DeviceAdminReceiver
- https://developer.android.com/reference/android/content/pm/LauncherApps
- https://developer.android.com/about/versions/14/features/app-screen-sharing
- https://developer.android.com/media/grow/media-projection
