# RMUL Session Probe

A separate, lightweight Android app for measuring Android-managed profile isolation and the resource footprint of one harmless test process.

It is **not** an Android virtual machine, app-cloning engine, or in-app guest OS.

## Two-profile isolation test

1. Install the same APK in the personal profile and managed work profile.
2. In the personal copy, increment the counter to a nonzero value (for example, 3) and copy its report.
3. Open the work-profile copy. It should show **Managed work profile**, a different Instance ID, and its own counter starting at 0.
4. Increment the work-profile counter, close and reopen that copy, and confirm its value persists independently.
5. Repeat the reopen check in the personal copy. Compare the package name, process UID, app-data directory, and Instance ID. The UID and data directory should differ between profiles.
6. Compare the reported total/available system RAM and process PSS/private-dirty memory. These are snapshots and vary with system load; they are not a prediction of how much RAM a full VM would need.

Do not reset either copy until both reports have been saved. Reset affects only the profile running that copy.

## What the memory fields mean

- **Total RAM / currently available system RAM:** system-wide values at report time.
- **App Java heap class:** Android's approximate per-app Java heap class, not installed RAM and not the process's total memory use.
- **Process PSS:** an estimate of the memory proportion attributed to this process, including shared pages apportioned across processes.
- **Private dirty memory:** private resident memory attributed to this process.

The probe uses Android public APIs, stores only a random installation ID and a local counter, and does not read or modify other apps.

## Build

```bash
gradle :session-probe:assembleDebug
```

APK output: `session-probe/build/outputs/apk/debug/session-probe-debug.apk`.
