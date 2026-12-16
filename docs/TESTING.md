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

## Result vocabulary

Use exact observations such as `Profiles detected: 2`, `Roblox installations detected: 2`, `Both launch requests accepted: yes`, and `Simultaneous gameplay: not yet verified`.
