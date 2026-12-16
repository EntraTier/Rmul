# RMUL session isolation and VM feasibility plan

## Target device facts currently available

- Device: TECNO BF7 (reported by the device probe)
- Android: 14 / API 34
- ABI: arm64-v8a is present
- Installed RAM: 4 GB, as reported by the user
- Available RAM at the first probe snapshot: 1,244 MB
- Android app memory class: 256 MB (approximate per-app Java heap class; not installed RAM)

The 1,244 MB free-RAM value is a momentary system-wide snapshot. It changes as apps and Android services start and stop. The Java heap class is not a measurement of the process's complete memory footprint.

## Architecture decision

### Full guest Android VM

Not a viable RMUL APK backend on the present evidence. Android's Virtualization Framework Java APIs are system APIs protected by the restricted `MANAGE_VIRTUAL_MACHINE` permission. A normal downloaded third-party APK does not receive that permission. Microdroid is designed to execute a payload in an isolated VM; it is not a full interactive Android guest for hosting an ordinary app UI.

Official platform references:
- https://source.android.com/docs/core/virtualization
- https://android.googlesource.com/platform/packages/modules/Virtualization/+/HEAD/libs/framework-virtualization/README.md
- https://source.android.com/docs/core/virtualization/writeavfapp

### Android-managed work profile

This remains the first supported session-isolation route to validate. Android owns the user/profile boundary and private app-data separation. RMUL can use public LauncherApps APIs to list and launch applications that Android exposes across associated profiles. This does not embed the other profile's Activity inside RMUL, does not create a guest OS, and does not guarantee Roblox will keep running in the background.

### In-process app container

Not selected for this build. Such engines often depend on framework/runtime interception and are compatibility-sensitive. RMUL will not add hooks or identity manipulation intended to bypass app integrity, anti-cheat, licensing, or service restrictions. Generic app compatibility and license/security review would be required before considering any container.

## Current experiment

The separate Session Probe APK checks that the same harmless package has independent app-private state in the personal and managed work profiles. This revision also records:
- Android-reported total and available system RAM
- approximate per-app Java heap class
- Session Probe process PSS
- Session Probe process private-dirty memory

PSS and available RAM are time-dependent measurements. They do not prove that Roblox, a 3D workload, or a full guest VM will fit in memory.

## Acceptance criteria before another backend is considered

1. The personal and work-profile reports have different Instance IDs.
2. Counters are independent and each persists after closing and reopening its own copy.
3. The app-data directories differ; process UIDs should also differ.
4. Both copies launch and remain stable without repeatedly restarting.
5. Resource measurements are collected with both copies launched separately, then compared under similar device conditions.
6. RMUL's normal app launcher and preview remain unchanged.

## Current test status

- Personal profile: first Session Probe launch succeeded on Android 14 / TECNO BF7.
- Managed work profile: no report has been reviewed yet, so cross-profile isolation is not yet marked passed.
- Full Android VM: not implemented. No VM-launch capability is claimed.
- Roblox-specific behavior: not yet tested by this experiment and is not inferred from the Session Probe results.

## Next device test

Use the same Session Probe APK in both profiles. Save the personal report after incrementing its counter to 3. Then open the work-profile copy and save its report before resetting either one. Compare both reports against the acceptance criteria above.
