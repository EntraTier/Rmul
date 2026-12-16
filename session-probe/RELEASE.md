# RMUL Session Probe v0.1.0-alpha.1

First public test build of RMUL Session Probe.

This is a separate, small Android test app for verifying Android-managed profile data separation. Each profile's copy stores its own random installation ID and counter in app-private preferences.

## How to test

1. Install this same APK in the personal profile and in the managed work profile.
2. Increment the counter in the personal-profile copy and copy its report.
3. Open the work-profile copy and compare the instance ID, counter, process UID, and app-data directory.
4. The IDs and counters should be independent.

Reset only affects the data belonging to the profile running that copy.

## Scope and limitations

- This is a profile-isolation test app, not a full Android VM.
- It does not host or clone third-party apps.
- It does not modify Roblox or bypass app security or integrity checks.
- The APK is debug-signed and intended for device testing, not production distribution.
