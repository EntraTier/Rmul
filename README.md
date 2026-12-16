# RMUL — Roblox Multi-Instance Manager

RMUL is a local Android app that discovers and launches Roblox installations in Android profiles exposed to the app.

An **instance** is one Roblox installation associated with one Android profile. It is not a virtual Android device. Android owns profile isolation, app processes, and background lifecycle decisions.

## MVP

- Discover accessible Android profiles with `LauncherApps`.
- Detect `com.roblox.client` in each accessible profile.
- Show a Roblox-only instance card for each profile.
- Request launch in the selected profile.
- Guide users through Android-managed Work profile setup when available.
- Show device/profile compatibility and honest status information.

## Important limits

RMUL does not create virtual Android devices, clone arbitrary applications, host cloud phones, mirror Roblox, automate gameplay, or keep apps alive in the background. Two installations do not prove simultaneous gameplay. That behavior requires physical-device testing.

## Test-build installation

The experimental debug build is labeled **RMUL Local Test** and uses the separate application ID `com.entratier.rmul.localtest`. It is intended to install alongside the existing `com.entratier.rmul` app; keep the normal RMUL installation and its profile setup intact.

## Development

- `docs/ARCHITECTURE.md` — product architecture and class ownership.
- `docs/DEVICE_COMPATIBILITY.md` — meaning of capability signals.
- `docs/TESTING.md` — target-device test plan.
- `session-probe/` — separate QA-only app for app-private profile data separation.

Build the main app with:

```bash
gradle :app:assembleDebug
```

Build the QA probe with:

```bash
gradle :session-probe:assembleDebug
```
