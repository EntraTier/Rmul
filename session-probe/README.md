# RMUL Session Probe

This is a separate, lightweight Android app used to verify whether Android keeps app-private data independent between the personal profile and the managed work profile.

It is **not** an Android virtual machine, app-cloning engine, or in-app guest OS.

## Test

1. Build and install `session-probe-debug.apk` in the personal profile.
2. Open it and increment the counter a few times. Copy the report.
3. Install the same APK inside the managed work profile and open that copy.
4. Compare the Instance ID, Counter, Process UID, and app data directory from the two reports.
5. The IDs and counters should be independent. Resetting one profile should not reset the other.

The app stores only a random instance ID and a counter in its own app-private SharedPreferences. It does not read data from the other profile or modify other apps.

## Build

```bash
gradle :session-probe:assembleDebug
```

The APK is created at `session-probe/build/outputs/apk/debug/session-probe-debug.apk`.
