# RMUL Virtualization Spike

Status: research and capability-validation branch; no production virtualization engine is implemented.

## Product goal

Investigate whether RMUL can host independent app sessions in a managed environment and present those sessions through a multi-instance manager. The intended user experience is a session launcher and window manager, not a read-only MediaProjection mirror.

## Current baseline

The current RMUL app is a Java Android application using public DevicePolicyManager / LauncherApps APIs for a managed work profile and MediaProjection for an optional read-only app-window preview. It is not an app virtualization engine. Keep the existing alpha.10 flow intact while investigating this subsystem.

## Platform findings

### Android Virtualization Framework (AVF)

AVF is not a viable dependency for an ordinary Play-distributed RMUL APK:
- The Java VM APIs are SystemApi and require the restricted MANAGE_VIRTUAL_MACHINE permission.
- Microdroid is a minimal, mostly headless guest intended for isolated workloads, not a complete interactive Android installation with normal app UI, system services, and graphics stack.
- Device support is optional and hardware/firmware dependent.

### In-process app-container virtualization

A VirtualApp-style container is closer to app cloning than a full Android VM. It typically virtualizes package identity and Android framework calls within the host process. This approach has significant compatibility risks:
- Hidden/private Android APIs and runtime internals change between Android releases.
- Apps using native libraries, complex graphics, Play services, integrity checks, or multi-process components may fail.
- A cloned package does not automatically get independent hardware-backed identity, a complete Android user, or guaranteed GPU isolation.
- Treat third-party virtualization engines as experimental until license, maintenance, security, API compatibility, and target-app behavior are verified.

Do not use framework hooks or identity spoofing to bypass app security, integrity checks, anti-cheat, licensing, or service restrictions.

### Full guest operating system

A true Android guest VM requires a supported virtualization stack, guest images, device drivers, input/display integration, storage management, and sufficient memory/CPU/GPU resources. A normal third-party Android app cannot assume KVM/hypervisor access. Software rendering is unlikely to provide acceptable performance for demanding 3D applications.

## Architecture decision gate

Do not select or integrate an engine until the target device facts are known:
- Manufacturer and exact model
- Android version and API level
- SoC / GPU
- RAM
- Whether the device is rooted (yes/no)
- Whether hardware virtualization support is exposed by the firmware

Evaluate these options against that device:
1. Public Android managed profile / secondary user: supported isolation, but not embedded guest Activities.
2. App-container engine: closest no-root clone-session prototype, but high compatibility risk and not a full VM.
3. Full VM: closest to a complete guest OS, but likely requires device-specific system support and substantial native engineering.

## Current safe prototype direction\n\nA separate `session-probe` APK is being added to test Android's real managed-profile isolation with a harmless app. It stores a random per-profile ID and counter in its own private preferences. It is a validation app, not a VM. VirtualApp-style containers remain research-only until their hooks, app compatibility, licensing, and Android 14 behavior can be audited; RMUL will not add mechanisms intended to defeat app integrity or anti-cheat checks.\n\n## Proposed implementation phases

1. **Capability probe (scaffolded):** RMUL now has a read-only diagnostic screen for Android version, ABI, RAM, storage, OpenGL renderer, managed-profile/PiP support, AVF feature flag, and whether this APK holds the restricted VM permission. It uses public APIs and does not request root or hidden permissions. Device-specific results still require running the APK on the target phone.
2. **Engine evaluation:** compare candidate engines for license, active maintenance, supported Android versions, ABI coverage, native graphics, multi-process behavior, and app compatibility. Do not import an engine into the production app yet.
3. **Minimal proof of concept:** use the separate RMUL Session Probe APK in the personal and managed work profiles to verify independent data and persistence. Then measure launch, input, audio, graphics, and lifecycle behavior for ordinary apps.
4. **Multi-session test:** measure memory and frame performance for two sessions before adding a session manager.
5. **Roblox compatibility assessment:** only after the generic test app passes. Do not bypass Roblox security or integrity controls; unsupported behavior is a stop condition.
6. **Product integration:** keep the existing profile launcher and preview as separate optional backends until the new backend is proven.

## Acceptance criteria

- Existing alpha.10 work-profile and preview behavior remains unchanged.
- One test app installs and launches inside the isolated environment without modifying the host installation.
- Session state survives a normal RMUL restart.
- Input, audio, graphics, and lifecycle behavior are measured, not assumed.
- A second session does not silently share app data with the first.
- Unsupported devices receive a clear explanation rather than a crash or false success.
- No release claim is made until real-device tests pass.

## Current implementation status\n\n- Added `VirtualizationDiagnosticsActivity` as a separate screen launched from the RMUL dashboard.\n- Added a branch-specific GitHub Actions workflow that builds a debug APK artifact without publishing a release or modifying `main`.\n- The diagnostic reports capability signals only; it does not start a VM or prove Roblox compatibility.\n\n## Current implementation status\n\n- The capability-check screen is merged into `main`.\n- The next branch adds a separate Session Probe APK for testing OS-managed profile isolation on physical hardware.\n- No full guest VM or in-process third-party app container has been implemented.\n\n## Immediate next input required

The exact target phone model, Android version, RAM, and root status are required before choosing an implementation path.