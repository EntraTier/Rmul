# RMUL physical-device testing

## Installing the experimental dashboard

The debug APK is labeled **RMUL Local Test** and has application ID `com.entratier.rmul.localtest`, so it can be installed alongside the normal RMUL package `com.entratier.rmul`. Do not uninstall the existing RMUL app to test this branch.

## Device under test

Record the exact model, Android version/API, ABI list, installed RAM, available RAM, and free storage with the compatibility screen.

## Phase 1: prove data separation

1. Install the same Session Probe build in Personal and Work.
2. Set Personal's counter to 3 and save its report.
3. Open Work's copy and save its report before resetting either copy.
4. Increment Work to 2, close and reopen it, and verify it remains 2.
5. Reopen Personal and verify it remains 3.
6. Compare Instance IDs, counters, app-data directories, process UIDs, and memory snapshots.

Do not mark profile isolation passed until both reports are available and meet the comparison criteria.

## Phase 2: Roblox installation discovery

1. Install Roblox independently through the app store in Personal and Work.
2. Open RMUL in Personal and refresh.
3. Confirm one card per accessible profile and the correct installed/not-installed state.
4. Open the RMUL copy in Work and verify that it lists only the Work installation.
5. Compare the results with each profile's app drawer.

## Phase 3: launch routing

1. Tap Open on the Personal instance.
2. Confirm Android opens the Personal Roblox installation.
3. Return to RMUL and launch the Work instance.
4. Confirm Android opens the Work-profile Roblox installation.
5. Check account/app state separation without sharing credentials between profiles.

## Phase 4: simultaneous behavior

Only after the discovery and launch tests pass:
- Test supported split-screen or other visible multi-window behavior.
- Observe whether both sessions remain responsive while switching.
- Test backgrounding, screen-off, memory pressure, and profile pause/quiet mode.
- Record observed behavior. Do not infer simultaneous gameplay from two cards or successful launch requests.

## Phase 6: Auto Wake Lock

1. Open RMUL in one Android profile and confirm **Auto Wake Lock** is disabled by default.
2. Enable it, then launch the Roblox installation shown by that profile.
3. Verify RMUL reports that the wake lock was acquired only after the launch request was accepted.
4. Return to RMUL and verify the lock is released when its Activity resumes.
5. Enable it again, launch Roblox, then return to RMUL and turn the setting off; verify release.
6. Repeat from the other profile and verify the preference is independent.
7. Confirm the screen can still turn off and record whether Roblox remains responsive. Do not treat a held wake lock as proof that Android will keep Roblox alive.

Record CPU wake-lock acquisition, release reason, display behavior, battery impact, and Roblox behavior separately.

## Result vocabulary

Use exact observations such as `Profiles detected: 2`, `Roblox installations detected: 2`, `Both launch requests accepted: yes`, and `Simultaneous gameplay: not yet verified`.


## Phase 5: friend reconnect

1. Open RMUL from the Personal profile and save a test friend's numeric Roblox user ID or official profile URL.
2. Tap **Reconnect / open friend profile** and verify Android opens the official Roblox profile link in the same Android profile (Roblox app or browser, according to link handling).
3. When the friend is online and allows joining, verify Roblox shows its own **Join Experience** option and that the user can complete the join.
4. Simulate a normal user-initiated retry by returning to RMUL and tapping Reconnect again; do not expect RMUL to detect disconnects automatically.
5. Open RMUL inside Work, save a different test user ID, and verify the Personal and Work copies retain different saved targets.
6. Clear each saved target and verify the UI returns to the empty state.

Do not mark friend joining as passed merely because the profile link opened. Record separately whether the Roblox profile opened, whether Join Experience appeared, and whether Roblox completed the join. Do not expect a join when the friend is offline, has joining disabled, or the experience blocks access.
