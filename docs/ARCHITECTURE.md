# RMUL local profile-based Roblox instance manager

RMUL manages Roblox installations that Android exposes through associated profiles on the same physical phone. Android remains responsible for profile isolation, app processes, and lifecycle decisions.

## Product definition

An **instance** means one Roblox installation associated with one accessible Android profile. It is not a separate virtual Android device.

The first target is Personal + one Work profile. RMUL:
1. Discovers the profiles exposed through Android's public `LauncherApps` API.
2. Checks for the Roblox package `com.roblox.client` in each accessible profile.
3. Displays a profile-specific Roblox instance card.
4. Requests launch in the selected profile using `LauncherApps.startMainActivity`.

A managed-profile copy sees only the current profile through `LauncherApps.getProfiles()`. The personal-profile copy may see the associated managed profile. RMUL does not enumerate arbitrary Android users.

## Source ownership

- `profile/ProfileManager.java`: runtime profile discovery and user-facing profile labels.
- `profile/WorkProfileSetup.java`: read-only checks for supported managed-profile provisioning.
- `instance/RobloxInstance.java`: one profile-associated Roblox installation.
- `instance/RobloxInstanceManager.java`: Roblox package discovery.
- `instance/RobloxLauncher.java`: revalidates visibility and asks Android to launch Roblox.
- `friends/FriendReconnectManager.java`: validates and stores a public friend user ID in profile-local app preferences; builds the official Roblox profile URL.
- `power/RobloxWakeLockController.java`: owns an opt-in, 60-minute maximum Android partial CPU wake lock and profile-local setting.
- `MainActivity.java`: dashboard/controller only.
- `diagnostics/DeviceCompatibilityActivity.java`: device/profile capability report.
- `session-probe/`: QA-only app for checking app-private data separation.

## Friend reconnect

- A saved friend target belongs to the Android profile that hosts that RMUL installation because Android app-private preferences are profile-isolated.
- RMUL opens the official Roblox user profile with an `ACTION_VIEW` HTTPS link. Android may route it to Roblox or a browser depending on app-link handling.
- The user completes the join through Roblox's own **Join Experience** control. Availability depends on the friend's online state, the friend's join/privacy settings, and experience access permissions.
- Reconnect is a user-triggered retry. RMUL does not monitor Roblox gameplay or disconnect state and does not claim that opening a profile means a server join succeeded.
- Only a numeric public user ID is stored. Passwords, cookies, and session tokens are never requested or stored.
- Roblox's older `userId` deep-link format is deprecated, so RMUL does not depend on that legacy direct-launch path.

## Auto Wake Lock

- The setting is opt-in and stored in the current RMUL Android profile's private preferences.
- RMUL acquires a `PARTIAL_WAKE_LOCK` only after Android accepts a Roblox launch request and only when the setting is enabled.
- The lock is bounded to 60 minutes, released when RMUL resumes, released immediately when the user disables the feature, and released on Activity destruction.
- This lock keeps the CPU awake; it does not keep the screen on.
- Battery use may increase. Android can still pause, restrict, or terminate Roblox. The lock does not guarantee background gameplay or prevent process termination.
- The app does not start a background service to hold the lock indefinitely.

## Platform constraints

- Runtime `UserHandle` objects are never persisted.
- A package being detected is not proof that it can remain running in the background.
- A successful launch API call means Android accepted a launch request; it does not prove the game finished starting.
- A second installation requires a real Android profile and an installation of Roblox in that profile.
- Work-profile creation remains subject to Android and manufacturer provisioning rules.
- Simultaneous gameplay is unverified until tested on physical devices.

## Out of scope

No guest Android VM, cloud-phone environment, app cloning engine, live mirror/PiP preview, gameplay automation, credential handling, or bypass of app/platform integrity restrictions is part of the MVP.
