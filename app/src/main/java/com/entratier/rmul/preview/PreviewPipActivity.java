package com.entratier.rmul.preview;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Process;
import android.provider.Settings;
import android.util.Rational;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.entratier.rmul.MainActivity;

import java.util.ArrayList;
import java.util.List;

public final class PreviewPipActivity extends Activity {
    public static final String ACTION_STOP_PREVIEW =
            "com.entratier.rmul.preview.pip.STOP";
    public static final String ACTION_RETURN_TO_RMUL =
            "com.entratier.rmul.preview.pip.RETURN";

    private SurfaceView previewSurface;
    private TextView statusText;
    private Button settingsButton;
    private ScreenPreviewService previewService;
    private boolean bound;
    private boolean serviceConnected;
    private boolean activityResumed;
    private boolean pipEntryAttempted;
    private boolean pipEntered;
    private boolean keepCaptureOnExit;

    private final ScreenPreviewService.PreviewListener pipListener =
            new ScreenPreviewService.PreviewListener() {
        @Override
        public void onPreviewStopped(String reason) {
            runOnUiThread(() -> {
                showStatus(reason);
                settingsButton.setVisibility(View.GONE);
            });
        }

        @Override
        public void onCapturedContentVisibilityChanged(boolean visible) {
            runOnUiThread(() -> {
                if (!visible && isInPictureInPictureMode()) {
                    showStatus("Android reports that the selected Roblox window is hidden. "
                            + "Keep Roblox visible; Android stops sharing a fully covered window.");
                } else if (visible && isInPictureInPictureMode()) {
                    hideStatus();
                }
            });
        }

        @Override
        public void onPipPresentationChanged(boolean active) {
            // MainActivity owns the dashboard presentation status. This callback
            // is intentionally present so the service can notify both activities.
        }

        @Override
        public void onPreviewDisplayPaused(boolean paused) {
            runOnUiThread(() -> {
                if (paused && isInPictureInPictureMode()) {
                    showStatus("Android paused the capture output. The selected window may be "
                            + "hidden, or Android may have paused screen sharing.");
                } else if (!paused && isInPictureInPictureMode()
                        && previewService != null
                        && previewService.isCapturedContentVisible()) {
                    hideStatus();
                }
            });
        }
    };

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            ScreenPreviewService.LocalBinder local =
                    (ScreenPreviewService.LocalBinder) binder;
            previewService = local.getService();
            serviceConnected = true;
            if (!previewService.isProjectionActive()) {
                showStatus("Live preview is no longer active. Return to RMUL and start it again.");
                finish();
                return;
            }

            previewService.setPipListener(pipListener);
            attachPreviewSurface();
            updatePictureInPictureParams();
            maybeEnterPipMode();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            serviceConnected = false;
            previewService = null;
            showStatus("Preview service disconnected.");
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        buildPreviewWindow();

        Intent serviceIntent = new Intent(this, ScreenPreviewService.class);
        bound = bindService(serviceIntent, connection, Context.BIND_AUTO_CREATE);
        if (!bound) {
            showStatus("Could not connect to RMUL's capture service.");
        }
        handleAction(getIntent());
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
        // Returning from Android's PiP permission screen should retry entry.
        pipEntryAttempted = false;
        attachPreviewSurface();
        maybeEnterPipMode();
    }

    @Override
    protected void onPostResume() {
        super.onPostResume();
        activityResumed = true;
        maybeEnterPipMode();
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        super.onPause();
    }

    @Override
    protected void onStop() {
        super.onStop();
        // A PiP Activity remains visible while pinned. If it is stopped outside
        // PiP, it no longer owns the visible preview surface.
        if (!isInPictureInPictureMode() && previewService != null) {
            previewService.setPipPresentationActive(false);
        }
    }

    private void buildPreviewWindow() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        previewSurface = new SurfaceView(this);
        root.addView(previewSurface, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout statusPanel = new LinearLayout(this);
        statusPanel.setOrientation(LinearLayout.VERTICAL);
        statusPanel.setPadding(18, 12, 18, 12);
        statusPanel.setBackgroundColor(0xDD101725);

        statusText = new TextView(this);
        statusText.setTextColor(Color.WHITE);
        statusText.setTextSize(12);
        statusText.setGravity(Gravity.CENTER);
        statusPanel.addView(statusText, new LinearLayout.LayoutParams(-1, -2));

        settingsButton = new Button(this);
        settingsButton.setText("Open PiP settings");
        settingsButton.setAllCaps(false);
        settingsButton.setOnClickListener(v -> openPictureInPictureSettings());
        LinearLayout.LayoutParams settingsParams =
                new LinearLayout.LayoutParams(-1, -2);
        settingsParams.topMargin = 6;
        statusPanel.addView(settingsButton, settingsParams);
        settingsButton.setVisibility(View.GONE);

        FrameLayout.LayoutParams statusParams = new FrameLayout.LayoutParams(
                -1, -2, Gravity.BOTTOM);
        root.addView(statusPanel, statusParams);
        statusPanel.setVisibility(View.GONE);

        setContentView(root);
        previewSurface.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder holder) {
                attachPreviewSurface();
                maybeEnterPipMode();
            }

            @Override
            public void surfaceChanged(
                    SurfaceHolder holder, int format, int width, int height) {
                attachPreviewSurface();
                updatePictureInPictureParams();
                maybeEnterPipMode();
            }

            @Override
            public void surfaceDestroyed(SurfaceHolder holder) {
                if (previewService != null) {
                    previewService.detachPreviewSurface(holder);
                }
            }
        });
    }

    private void attachPreviewSurface() {
        if (!serviceConnected || previewService == null || previewSurface == null
                || !previewService.isProjectionActive()) {
            return;
        }
        SurfaceHolder holder = previewSurface.getHolder();
        Surface surface = holder.getSurface();
        if (surface == null || !surface.isValid()) return;

        Rect frame = holder.getSurfaceFrame();
        int width = Math.max(1, frame.width());
        int height = Math.max(1, frame.height());
        int density = getResources().getDisplayMetrics().densityDpi;
        previewService.attachPreviewSurface(holder, width, height, density);
    }

    private PictureInPictureParams buildPictureInPictureParams() {
        int width = previewService != null ? previewService.getCapturedWidth() : 16;
        int height = previewService != null ? previewService.getCapturedHeight() : 9;
        double aspect = (double) Math.max(1, width) / Math.max(1, height);
        aspect = Math.max(0.42, Math.min(2.39, aspect));
        Rational ratio = new Rational(
                Math.max(1, (int) Math.round(aspect * 1000)), 1000);

        List<RemoteAction> actions = new ArrayList<>();
        Intent stopIntent = new Intent(this, PreviewPipActivity.class)
                .setAction(ACTION_STOP_PREVIEW);
        PendingIntent stopPending = PendingIntent.getActivity(
                this, 7811, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        actions.add(new RemoteAction(
                Icon.createWithResource(this, android.R.drawable.ic_media_pause),
                "Stop preview", "Stop the RMUL live preview", stopPending));

        Intent returnIntent = new Intent(this, PreviewPipActivity.class)
                .setAction(ACTION_RETURN_TO_RMUL);
        PendingIntent returnPending = PendingIntent.getActivity(
                this, 7812, returnIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        actions.add(new RemoteAction(
                Icon.createWithResource(this, android.R.drawable.ic_menu_view),
                "Open RMUL", "Return to the RMUL dashboard", returnPending));

        PictureInPictureParams.Builder builder =
                new PictureInPictureParams.Builder()
                        .setAspectRatio(ratio)
                        .setActions(actions);

        Rect sourceBounds = new Rect();
        if (previewSurface != null && previewSurface.getGlobalVisibleRect(sourceBounds)) {
            builder.setSourceRectHint(sourceBounds);
        }
        if (Build.VERSION.SDK_INT >= 31) {
            builder.setAutoEnterEnabled(true);
        }
        return builder.build();
    }

    private void updatePictureInPictureParams() {
        if (Build.VERSION.SDK_INT >= 26) {
            setPictureInPictureParams(buildPictureInPictureParams());
        }
    }

    private void maybeEnterPipMode() {
        if (!activityResumed || !serviceConnected || previewService == null
                || previewSurface == null || pipEntryAttempted
                || isInPictureInPictureMode() || Build.VERSION.SDK_INT < 26) {
            return;
        }

        Surface surface = previewSurface.getHolder().getSurface();
        if (surface == null || !surface.isValid()) return;
        pipEntryAttempted = true;

        if (!getPackageManager().hasSystemFeature(
                PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            previewService.setPipPresentationActive(false);
            showStatus("This Android device does not provide Picture-in-Picture support. "
                    + "RMUL can still show the preview while open, but Android cannot make it float.");
            settingsButton.setVisibility(View.GONE);
            return;
        }

        int appOpMode = getPictureInPictureAppOpMode();
        if (appOpMode == AppOpsManager.MODE_IGNORED
                || appOpMode == AppOpsManager.MODE_ERRORED) {
            previewService.setPipPresentationActive(false);
            showPipSettingsMessage();
            return;
        }

        try {
            PictureInPictureParams params = buildPictureInPictureParams();
            setPictureInPictureParams(params);
            boolean accepted = enterPictureInPictureMode(params);
            if (!accepted && !isInPictureInPictureMode()) {
                previewService.setPipPresentationActive(false);
                showPipSettingsMessage();
            }
        } catch (RuntimeException exception) {
            previewService.setPipPresentationActive(false);
            String reason = exception.getMessage();
            if (reason == null || reason.trim().isEmpty()) {
                reason = exception.getClass().getSimpleName();
            }
            showStatus("Android rejected PiP: " + reason
                    + ". Check RMUL's Picture-in-picture access in Android app settings.");
            settingsButton.setVisibility(View.VISIBLE);
        }
    }

    private int getPictureInPictureAppOpMode() {
        try {
            AppOpsManager appOps = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
            if (appOps == null) return AppOpsManager.MODE_DEFAULT;
            return appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
                    Process.myUid(),
                    getPackageName());
        } catch (RuntimeException exception) {
            return AppOpsManager.MODE_DEFAULT;
        }
    }

    private void showPipSettingsMessage() {
        showStatus("Picture-in-Picture is disabled for RMUL. Open Android Settings, "
                + "find RMUL, open Picture-in-picture, and enable Allow picture-in-picture.");
        settingsButton.setVisibility(View.VISIBLE);
    }

    private void openPictureInPictureSettings() {
        try {
            Intent settings = new Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(settings);
        } catch (RuntimeException exception) {
            showStatus("Could not open Android's RMUL app settings. Open Settings > Apps > RMUL manually.");
        }
    }

    private void showStatus(String message) {
        if (statusText != null) {
            statusText.setText(message);
            View panel = (View) statusText.getParent();
            if (panel != null) panel.setVisibility(View.VISIBLE);
        }
    }

    private void hideStatus() {
        if (statusText != null && statusText.getParent() instanceof View) {
            ((View) statusText.getParent()).setVisibility(View.GONE);
        }
    }

    @Override
    public void onPictureInPictureModeChanged(
            boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        pipEntered = isInPictureInPictureMode;
        if (previewService != null && isInPictureInPictureMode) {
            // Only mark the floating Activity as surface owner after Android
            // confirms that the transition actually succeeded.
            previewService.setPipPresentationActive(true);
        }
        if (isInPictureInPictureMode) {
            hideStatus();
        }
    }

    private void handleAction(Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        if (ACTION_STOP_PREVIEW.equals(intent.getAction())) {
            if (previewService != null) {
                previewService.stopCaptureByUser();
            } else {
                startService(new Intent(this, ScreenPreviewService.class)
                        .setAction(ScreenPreviewService.ACTION_STOP));
            }
            keepCaptureOnExit = true;
            finish();
        } else if (ACTION_RETURN_TO_RMUL.equals(intent.getAction())) {
            keepCaptureOnExit = true;
            Intent open = new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(open);
            finish();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleAction(intent);
    }

    @Override
    protected void onDestroy() {
        if (previewService != null) {
            previewService.setPipListener(null);
            previewService.setPipPresentationActive(false);
        }
        if (isFinishing() && !keepCaptureOnExit
                && previewService != null && previewService.isProjectionActive()) {
            previewService.stopCaptureByUser();
        }
        if (bound) {
            unbindService(connection);
            bound = false;
        }
        super.onDestroy();
    }
}
