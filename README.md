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

## Friend reconnect

The dashboard can save one friend's public Roblox user ID (or official profile URL) in the private storage of the Android profile running that RMUL copy. **Reconnect / open friend profile** opens the official Roblox user profile. Use Roblox's own **Join Experience** option when it appears.

The friend must be online in a joinable experience, allow joining through their Roblox privacy settings, and the account must have permission to enter that experience. RMUL cannot force a join, confirm that the game finished loading, detect a disconnect, or guarantee the friend remains in the same server. Reconnect is a manual retry that reopens the saved profile. Open the RMUL copy inside each Android profile to save a separate target for that profile's Roblox account.

RMUL stores only the public numeric user ID locally. It does not collect Roblox passwords, authentication cookies, or session tokens.

## Auto Wake Lock

The optional **Auto Wake Lock** setting acquires an Android partial CPU wake lock after RMUL receives a successful Roblox launch request. The display may still turn off. RMUL releases the lock when its dashboard resumes or the user disables the setting; Android also enforces a 60-minute timeout as a fallback. The preference is local to the Android profile running that RMUL copy.

A partial wake lock can increase battery use. It does not prevent Android from pausing, restricting, or stopping Roblox, and it is not a background-gameplay guarantee. Keep it disabled when it is not needed.

## Important limits

RMUL does not create virtual Android devices, clone arbitrary applications, host cloud phones, mirror Roblox, automate gameplay, store Roblox credentials, or keep apps alive in the background. Two installations do not prove simultaneous gameplay. That behavior requires physical-device testing.

## Root-assisted sandbox research

RMUL is exploring a separate optional sandbox backend for compatible apps, beginning with an RMUL-owned test application. The current Android-profile mode remains the supported path for Roblox. Rooted or virtualized Roblox execution is intentionally excluded because Roblox's published Android integrity guidance says rooted and virtual environments may be unsupported. See [`docs/ROOTED_SANDBOX_PLAN.md`](docs/ROOTED_SANDBOX_PLAN.md) for the architecture, feasibility gates, and limits.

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
