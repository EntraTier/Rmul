# RMUL Root-Assisted Sandbox — Research Plan

## Decision

RMUL will explore an optional **root-assisted sandbox mode** as a separate backend. It will not replace the current Android-profile manager.

The two modes have different jobs:

| Mode | Execution model | Intended use |
|---|---|---|
| Android profile mode | Real Android profile and official app installation | Existing Roblox launcher and profile separation |
| Local sandbox mode | Host-managed app container | Compatible apps that permit virtualization, beginning with an RMUL-owned test app |

The current profile discovery, instance cards, Roblox launcher, friend reconnect, and Auto Wake Lock features remain separate from the sandbox research. A sandbox failure must never break the existing mode.

## Compatibility decision for Roblox

**Do not virtualize Roblox in RMUL.**

Roblox's current support documentation says rooted Android devices are unsupported and documents integrity checks that may require a trusted OS and locked bootloader. Roblox also identifies virtual machines as unsupported for ordinary player access, and says modified clients or software that changes how Roblox works can result in account action.

References:
- https://en.help.roblox.com/hc/en-us/articles/49648939984916-Android-Remote-Attestation
- https://en.help.roblox.com/hc/en-us/articles/24275616578708-Anti-cheat-Messages
- https://en.help.roblox.com/hc/mt/articles/56300668614548-Third-Party-Programs-and-Your-Roblox-Account

This is a compatibility and account-safety boundary, not a challenge to work around. RMUL must not:
- hide root, virtualization, emulation, or an unlocked bootloader from Roblox;
- spoof device properties, app identity, signatures, package metadata, or attestation results;
- modify or patch Roblox APKs or alter Roblox runtime behavior;
- intercept Roblox authentication, read cookies/session tokens, or copy account data;
- bypass anti-cheat, integrity, or other platform security checks;
- inject gameplay input or automate reconnect/server selection in Roblox.

On rooted devices, the Roblox path remains the official, unmodified installation in Android profile mode where the device and experience allow it. If Roblox rejects the device's integrity state, RMUL must explain that and must not attempt to conceal it.

## What the VirtualApp research tells us

The reviewed ISEKHON/VirtualApp fork describes itself as a host-based Android virtualization engine, not a complete guest Android VM. Its README claims Android 5.0–14 compatibility and says it does not require root, but also warns that it is highly unstable and not recommended for production. It lists Android 14 limitations including disabled Xposed modules, signature-related compatibility issues, SELinux denials, and external-storage issues.

Reference:
- https://github.com/ISEKHON/VirtualApp

This is enough to justify a research spike, not enough to select it as a production dependency. Before any integration, RMUL must review the exact commit, license, dependency licenses, native code, security model, supported Android APIs, ABI coverage, and open issues. A README compatibility claim is not device verification.

Root is not a shortcut to a reliable virtualization engine. The hard work is framework compatibility, process lifecycle, storage separation, graphics, notifications, permissions, and app-specific behavior. A root grant does not automatically solve those problems.

## Target architecture

Keep the root-facing component small and independent from the ordinary RMUL UI.

```text
RMUL
├── Existing profile manager (unchanged)
│   ├── Profile discovery
│   ├── Roblox installation detection
│   └── Official Roblox launch
│
└── Optional local sandbox mode (research)
    ├── Sandbox UI / instance list
    ├── Sandbox session catalog
    ├── Sandbox backend interface
    │   └── Runtime adapter (not selected yet)
    ├── Per-session private data container
    └── Optional root capability broker
        ├── Explicit user consent
        ├── Narrow allow-listed operations
        ├── No network listener
        └── No access to other apps' secrets
```

### Proposed module boundaries

- `sandbox/SandboxBackend.java`: a narrow interface for checking capability, installing an explicitly supported test package, launching a session, stopping a session, and reporting runtime status. It must not expose arbitrary hook or memory-access APIs.
- `sandbox/SandboxSession.java`: an RMUL-owned session record with a random local ID, package/version reference, creation time, and lifecycle state. Do not store credentials or tokens.
- `sandbox/SandboxSessionStore.java`: stores only RMUL metadata and session container references. Each session has a distinct app-private data location.
- `sandbox/SandboxCompatibilityReport.java`: describes unsupported API levels, ABI mismatches, missing native libraries, runtime crashes, graphics limitations, and denied permissions.
- `root/RootCapabilityChecker.java`: an explicit, read-only check initiated by the user. It must not silently request root at startup.
- `root/RootOperationBroker.java`: if root support is later justified, mediate a tiny fixed set of reviewed operations. Do not provide a general-purpose root shell to the sandbox runtime.

The implementation must fail closed: if the runtime or root broker is unavailable, RMUL returns to its existing profile mode.

## Isolation and security requirements

- Start with an RMUL-owned demonstration app, not Roblox or another app whose security controls would be bypassed.
- Never copy another app's private data, account sessions, passwords, cookies, or authentication tokens.
- Use separate per-session storage and explicit cleanup controls.
- Keep networking, notifications, media, and file access opt-in and visible to the user.
- Never make the root service a general-purpose command executor or expose it over a network socket.
- Keep root operations in a small isolated component with a narrow IPC contract. Follow Android's guidance to minimize root code and separate it from untrusted app data:
  https://source.android.com/docs/security/overview/implement
- Do not use signature spoofing, identity spoofing, hidden-API tricks, or anti-detection modules as compatibility fixes.
- Do not add Xposed modules or runtime patching to the first prototype.

## Phased development plan

### Phase 0 — feasibility and dependency review

1. Record the exact test phone model, SoC, Android API level, ABI, available RAM, GPU, bootloader state, root manager/provider, and SELinux mode.
2. Audit the selected VirtualApp fork at a pinned commit, including its license, all native libraries, dependencies, known issues, and supported API range.
3. Create a feature matrix for Android API 26–36 and test only the API/ABI combinations the fork explicitly supports.
4. Write a threat model for session data separation and the root broker.
5. Keep the existing Android-profile mode as the control group.

**Exit criteria:** a reviewed candidate backend, known licensing, supported test matrix, and a documented reason to proceed or stop.

### Phase 1 — root capability diagnostics (no system changes)

1. Add a user-triggered root capability check.
2. Report root available, denied, unavailable, or not checked.
3. Do not change system settings, boot configuration, app installation, SELinux, or other app data.
4. Do not run root commands automatically during startup.

**Exit criteria:** the app reports capability accurately without altering the device.

### Phase 2 — sandbox proof of concept

1. Build a minimal RMUL-owned demo APK with a visible counter and a simple screen.
2. Create one sandbox session.
3. Verify its preferences and files are separate from the normal demo app.
4. Stop and relaunch the session and confirm its state is preserved.
5. Confirm that removing the session deletes only that session's own data.

**Exit criteria:** demonstrable isolation for the RMUL-owned test app, repeatable launches, and no access to unrelated app data.

### Phase 3 — multiple sessions of the demo app

1. Create two sessions from the same RMUL-owned demo package.
2. Confirm their app state, files, and lifecycle are separate.
3. Measure startup time, memory, CPU, graphics behavior, and crash rate.
4. Enforce a conservative session limit based on device memory.

**Exit criteria:** both sessions can be opened and stopped without data crossover or host instability.

### Phase 4 — presentation and input evaluation

1. Test whether the backend can display one or more app surfaces using supported Android APIs.
2. Start with a read-only preview.
3. Add normal user-controlled interaction only if the backend supports it safely and transparently.
4. Do not implement automated game input or stealth injection.

**Exit criteria:** stable rendering and clear input ownership on the target device.

### Phase 5 — app compatibility allow-list

Only evaluate apps that permit this kind of runtime environment. Add an app only after a specific compatibility test and permission review. Roblox is excluded from the sandbox allow-list.

## Acceptance criteria

The sandbox research is successful only when:
- the existing Android-profile mode still builds and behaves as before;
- the demo app runs in two independently stored sandbox sessions;
- each session can be stopped and deleted without affecting another;
- the root broker is optional, explicit, narrowly scoped, and unavailable to sandboxed apps;
- no app identity, signature, device attestation, or integrity result is falsified;
- unsupported devices fail closed with a clear compatibility explanation.

## Current status

- [x] Preserve the current profile-based RMUL mode.
- [x] Confirm the Roblox rooted/virtualized environment limitation from official support documentation.
- [x] Review a candidate VirtualApp fork's documented scope and warning.
- [ ] Complete source, license, and dependency audit.
- [ ] Implement user-triggered root capability diagnostics.
- [ ] Build the RMUL-owned demo sandbox proof of concept.
- [ ] Verify two isolated demo sessions on a physical rooted test device.
- [ ] Decide whether a third-party sandbox backend is maintainable.

No rooted virtualization engine or Roblox sandbox support is claimed at this stage.
