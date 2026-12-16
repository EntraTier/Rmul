package com.entratier.rmul.preview;

import android.app.Activity;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Rational;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.FrameLayout;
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
    private ScreenPreviewService previewService;
    private boolean bound;
    private boolean keepCaptureOnExit;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            ScreenPreviewService.LocalBinder local =
                    (ScreenPreviewService.LocalBinder) binder;
            previewService = local.getService();
            if (!previewService.isProjectionActive()) {
                showStatus("Live preview is no longer active. Return to RMUL and start it again.");
                finish();
                return;
            }
            attachPreviewSurface();
            updatePictureInPictureParams();
            enterPipMode();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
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

    private void buildPreviewWindow() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        previewSurface = new SurfaceView(this);
        root.addView(previewSurface, new FrameLayout.LayoutParams(-1, -1));

        statusText = new TextView(this);
        statusText.setTextColor(Color.WHITE);
        statusText.setTextSize(12);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(20, 12, 20, 12);
        statusText.setBackgroundColor(0x99000000);
        FrameLayout.LayoutParams statusParams = new FrameLayout.LayoutParams(
                -1, -2, Gravity.BOTTOM);
        root.addView(statusText, statusParams);
        statusText.setVisibility(android.view.View.GONE);

        setContentView(root);
        previewSurface.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder holder) {
                attachPreviewSurface();
            }

            @Override
            public void surfaceChanged(
                    SurfaceHolder holder, int format, int width, int height) {
                attachPreviewSurface();
                updatePictureInPictureParams();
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
        if (!bound || previewService == null || previewSurface == null
                || !previewService.isProjectionActive()) {
            return;
        }
        SurfaceHolder holder = previewSurface.getHolder();
        Surface surface = holder.getSurface();
        if (surface == null || !surface.isValid()) return;

        android.graphics.Rect frame = holder.getSurfaceFrame();
        int width = Math.max(1, frame.width());
        int height = Math.max(1, frame.height());
        int density = getResources().getDisplayMetrics().densityDpi;
        previewService.attachPreviewSurface(holder, width, height, density);
    }

    private void updatePictureInPictureParams() {
        if (Build.VERSION.SDK_INT < 26) return;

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
                "Stop preview",
                "Stop the RMUL live preview",
                stopPending));

        Intent returnIntent = new Intent(this, PreviewPipActivity.class)
                .setAction(ACTION_RETURN_TO_RMUL);
        PendingIntent returnPending = PendingIntent.getActivity(
                this, 7812, returnIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        actions.add(new RemoteAction(
                Icon.createWithResource(this, android.R.drawable.ic_menu_view),
                "Open RMUL",
                "Return to the RMUL dashboard",
                returnPending));

        PictureInPictureParams params = new PictureInPictureParams.Builder()
                .setAspectRatio(ratio)
                .setActions(actions)
                .build();
        setPictureInPictureParams(params);
    }

    private void enterPipMode() {
        if (Build.VERSION.SDK_INT >= 26 && !isInPictureInPictureMode()) {
            updatePictureInPictureParams();
            enterPictureInPictureMode(
                    new PictureInPictureParams.Builder()
                            .setAspectRatio(currentAspectRatio())
                            .setActions(buildActions())
                            .build());
        }
    }

    private Rational currentAspectRatio() {
        int width = previewService != null ? previewService.getCapturedWidth() : 16;
        int height = previewService != null ? previewService.getCapturedHeight() : 9;
        double aspect = (double) Math.max(1, width) / Math.max(1, height);
        aspect = Math.max(0.42, Math.min(2.39, aspect));
        return new Rational(Math.max(1, (int) Math.round(aspect * 1000)), 1000);
    }

    private List<RemoteAction> buildActions() {
        updatePictureInPictureParams();
        // The parameters have already been applied; return a stable action list
        // for the explicit initial enter call.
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
        return actions;
    }

    private void showStatus(String message) {
        if (statusText != null) {
            statusText.setText(message);
            statusText.setVisibility(android.view.View.VISIBLE);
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
    public void onPictureInPictureModeChanged(
            boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        if (statusText != null && isInPictureInPictureMode) {
            statusText.setVisibility(android.view.View.GONE);
        }
    }

    @Override
    protected void onDestroy() {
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
