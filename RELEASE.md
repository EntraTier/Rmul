# RMUL v0.2.0-alpha.1

This alpha moves the first-run experience to an in-app dashboard and adds an Android 14+ app-window preview using the MediaProjection API.

## Included

- Local launchable-app dashboard.
- User-consented selected-app-window capture.
- Live, view-only preview in the RMUL dashboard.
- Foreground capture service with an in-app and notification stop control.
- Minimal permissions: screen-capture consent and optional notification permission.

## Known limitations

- This is not a local Android virtualization/container engine.
- The selected app remains a normal Android app managed by Android.
- The embedded preview is view-only; touches in RMUL do not control the selected app.
- App-window capture requires Android 14 (API 34) or newer.
- Device and app compatibility needs physical-device testing.
- This is a debug-signed alpha build, not a production release.
