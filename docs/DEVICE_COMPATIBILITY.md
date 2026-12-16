# Device compatibility

RMUL reports only what the current app copy can observe through supported Android APIs.

## Signals

- Android version, API level, manufacturer/model, and supported ABIs.
- Profiles returned by `LauncherApps.getProfiles()`.
- Roblox launcher activities returned by `LauncherApps.getActivityList("com.roblox.client", user)`.
- Android-reported total and currently available system RAM.
- Managed-profile provisioning availability as reported by `DevicePolicyManager` and the system provisioning activity.

## Interpretation

Keep these states separate:
- **Profile detected:** Android exposed a profile handle to this RMUL copy.
- **Roblox detected:** the Roblox app has a visible launch entry in that profile.
- **Launch request accepted:** the public LauncherApps launch call returned without an exception.
- **Simultaneous gameplay verified:** both actual Roblox sessions behaved as required during physical-device testing.

The first three do not prove the fourth. RAM is a changing system snapshot, not a fixed workload budget. A profile may be paused or unavailable.
