# RMUL v0.3.0-alpha.1

This alpha restores the managed-work-profile path and connects the profile-owned RMUL copy to its own app list and Roblox store shortcut.

## Included

- Device capability, admin-state, provisioning-service, and OEM-block checks before showing secondary-profile setup.
- Correct ComponentName Parcelable provisioning extra.
- Exported provisioning-mode activity and profile-provisioning completion receiver.
- Enables the managed profile with setProfileEnabled() and attempts to open RMUL inside the new profile.
- Empty device-admin policy set; no wipe, lock, or camera policies.
- Profile-scoped app listing and launching through public LauncherApps APIs.
- Work-profile-local Roblox install/open shortcut through the app store.
- Launcher icon.
- Instrumentation tests for the provisioning Parcelable and GET_PROVISIONING_MODE result.
- Existing user-consented, view-only app-window preview.

## Limitations

- Work-profile creation depends on Android and OEM support; some consumer phones block third-party DPC/profile owners.
- Roblox must be installed separately in the work profile through its app store; the user may need a managed Play account in that profile.
- The app-window preview requires Android 14 QPR2+ supported firmware and is view-only.
- This does not provide two Roblox clients inside one Android user or a 24/7 keep-alive guarantee.
- Emulator instrumentation tests do not replace testing the work-profile setup on physical devices.
- This is a debug-signed alpha build, not a production release.
