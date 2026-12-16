package com.entratier.rmul;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.ServiceConnection;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Process;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.entratier.rmul.preview.ScreenPreviewService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int REQUEST_CAPTURE = 5101;
    private static final int REQUEST_NOTIFICATIONS = 5102;

    private static final int BG = Color.rgb(10, 15, 29);
    private static final int PANEL = Color.rgb(22, 30, 49);
    private static final int TILE = Color.rgb(31, 42, 65);
    private static final int WHITE = Color.rgb(242, 246, 255);
    private static final int MUTED = Color.rgb(163, 178, 204);
    private static final int BLUE = Color.rgb(128, 169, 255);
    private static final int GREEN = Color.rgb(126, 220, 176);

    private LauncherApps launcherApps;
    private LinearLayout root;
    private LinearLayout appList;
    private SurfaceView previewSurface;
    private TextView previewStatus;
    private TextView previewCompatibility;
    private Button previewButton;

    private ScreenPreviewService previewService;
    private boolean bound;
    private boolean captureRequested;

    private final ScreenPreviewService.PreviewListener previewListener = new ScreenPreviewService.PreviewListener() {
        @Override
        public void onPreviewStopped(String reason) {
            runOnUiThread(() -> {
                captureRequested = false;
                updatePreviewUi(false, reason);
            });
        }
    };

    private final ServiceConnection previewConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            ScreenPreviewService.LocalBinder localBinder =
                    (ScreenPreviewService.LocalBinder) binder;
            previewService = localBinder.getService();
            bound = true;
            previewService.setListener(previewListener);
            attachPreviewSurface();
            if (previewService.isProjectionActive()) {
                updatePreviewUi(true, "Connected to Android's selected app-window stream.");
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            bound = false;
            previewService = null;
            captureRequested = false;
            updatePreviewUi(false, "Preview service disconnected.");
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        launcherApps = (LauncherApps) getSystemService(LAUNCHER_APPS_SERVICE);
        buildDashboard();
        loadLocalApps();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (launcherApps != null && appList != null) {
            loadLocalApps();
        }
    }

    private void buildDashboard() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(26), dp(20), dp(28));
        scroll.addView(root);
        setContentView(scroll);

        TextView eyebrow = text("ENTRATIER  /  ANDROID WORKSPACE", 10, BLUE, true);
        eyebrow.setLetterSpacing(0.12f);
        root.addView(eyebrow);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams titleRowParams = params(-1, -2);
        titleRowParams.topMargin = dp(5);
        root.addView(titleRow, titleRowParams);

        TextView title = text("RMUL", 34, WHITE, true);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView version = text("ALPHA 0.2", 10, GREEN, true);
        titleRow.addView(version);

        TextView subtitle = text(
                "A local app workspace with an optional live app-window preview.",
                14, MUTED, false);
        LinearLayout.LayoutParams subtitleParams = params(-1, -2);
        subtitleParams.topMargin = dp(3);
        root.addView(subtitle, subtitleParams);

        LinearLayout previewCard = card(root);
        TextView previewHeading = text("LIVE APP WINDOW", 11, BLUE, true);
        previewHeading.setLetterSpacing(0.08f);
        previewCard.addView(previewHeading);

        TextView previewExplanation = text(
                "Choose an app window in Android's screen-sharing prompt. RMUL will show its live picture here. The selected app still runs normally under Android; this preview is view-only.",
                13, MUTED, false);
        LinearLayout.LayoutParams explanationParams = params(-1, -2);
        explanationParams.topMargin = dp(9);
        previewCard.addView(previewExplanation, explanationParams);

        previewCompatibility = text(
                "Checking Android capture support…",
                12, MUTED, false);
        LinearLayout.LayoutParams compatibilityParams = params(-1, -2);
        compatibilityParams.topMargin = dp(12);
        previewCard.addView(previewCompatibility, compatibilityParams);

        previewStatus = text(
                "Preview stopped.",
                12, MUTED, false);
        LinearLayout.LayoutParams statusParams = params(-1, -2);
        statusParams.topMargin = dp(8);
        previewCard.addView(previewStatus, statusParams);

        previewSurface = new SurfaceView(this);
        previewSurface.setBackgroundColor(Color.BLACK);
        LinearLayout.LayoutParams surfaceParams = params(-1, dp(220));
        surfaceParams.topMargin = dp(10);
        previewCard.addView(previewSurface, surfaceParams);
        previewSurface.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder holder) {
                attachPreviewSurface();
            }

            @Override
            public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
                attachPreviewSurface();
            }

            @Override
            public void surfaceDestroyed(SurfaceHolder holder) {
                if (bound && previewService != null) {
                    previewService.detachPreviewSurface();
                }
            }
        });

        previewButton = button("Start live preview");
        LinearLayout.LayoutParams previewButtonParams = params(-1, dp(50));
        previewButtonParams.topMargin = dp(12);
        previewCard.addView(previewButton, previewButtonParams);
        previewButton.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT < 34) {
                showPreviewCompatibility();
            } else if (captureRequested || (bound && previewService != null
                    && previewService.isProjectionActive())) {
                stopPreview();
            } else {
                requestPreviewPermissionsAndStart();
            }
        });
        configurePreviewCompatibility();

        TextView privacy = text(
                "Privacy: Android asks you to approve every capture. RMUL does not request microphone, accessibility, overlay, or storage access. You can stop sharing from RMUL or Android's screen-sharing indicator.",
                11, MUTED, false);
        LinearLayout.LayoutParams privacyParams = params(-1, -2);
        privacyParams.topMargin = dp(10);
        previewCard.addView(privacy, privacyParams);

        TextView appHeader = text("APPS ON THIS PHONE", 11, BLUE, true);
        appHeader.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams appHeaderParams = params(-1, -2);
        appHeaderParams.topMargin = dp(24);
        root.addView(appHeader, appHeaderParams);

        TextView appHint = text(
                "Open a native app normally, then return to RMUL and start an app-window preview. Native app controls remain in the Android app itself.",
                12, MUTED, false);
        LinearLayout.LayoutParams appHintParams = params(-1, -2);
        appHintParams.topMargin = dp(7);
        root.addView(appHint, appHintParams);

        appList = new LinearLayout(this);
        appList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams listParams = params(-1, -2);
        listParams.topMargin = dp(10);
        root.addView(appList, listParams);

        TextView roadmap = text(
                "The old secondary-profile setup is paused while this in-app preview stage is tested. A preview is not an isolated app clone and cannot send touches into the captured app.",
                11, MUTED, false);
        LinearLayout.LayoutParams roadmapParams = params(-1, -2);
        roadmapParams.topMargin = dp(22);
        root.addView(roadmap, roadmapParams);
    }

    private void loadLocalApps() {
        if (appList == null || launcherApps == null) return;
        appList.removeAllViews();

        List<LauncherActivityInfo> apps;
        try {
            apps = new ArrayList<>(
                    launcherApps.getActivityList(null, Process.myUserHandle()));
        } catch (RuntimeException exception) {
            appList.addView(text(
                    "Android did not allow RMUL to read the launchable app list.",
                    13, MUTED, false));
            return;
        }

        apps.removeIf(info -> getPackageName().equals(
                info.getApplicationInfo().packageName));
        apps.sort(Comparator.comparing(
                info -> info.getLabel().toString().toLowerCase(Locale.ROOT)));

        if (apps.isEmpty()) {
            appList.addView(text("No launchable apps were found.", 13, MUTED, false));
            return;
        }

        for (LauncherActivityInfo info : apps) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(9), dp(10), dp(9));
            row.setBackground(roundRect(TILE, 14));

            LinearLayout.LayoutParams rowParams = params(-1, -2);
            rowParams.topMargin = dp(7);
            appList.addView(row, rowParams);

            ImageView icon = new ImageView(this);
            Drawable drawable = info.getBadgedIcon(0);
            if (drawable != null) icon.setImageDrawable(drawable);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(40), dp(40));
            iconParams.rightMargin = dp(11);
            row.addView(icon, iconParams);

            LinearLayout names = new LinearLayout(this);
            names.setOrientation(LinearLayout.VERTICAL);
            names.addView(text(info.getLabel().toString(), 14, WHITE, true));
            names.addView(text(info.getApplicationInfo().packageName, 10, MUTED, false));
            row.addView(names, new LinearLayout.LayoutParams(0, -2, 1f));

            TextView open = text("OPEN", 11, BLUE, true);
            row.addView(open);

            row.setOnClickListener(v -> {
                try {
                    launcherApps.startMainActivity(
                            info.getComponentName(),
                            Process.myUserHandle(),
                            new Rect(),
                            new Bundle());
                } catch (SecurityException | IllegalStateException exception) {
                    Toast.makeText(
                            this,
                            "Android did not allow that app to launch.",
                            Toast.LENGTH_LONG).show();
                }
            });
        }
    }


    private void configurePreviewCompatibility() {
        String androidVersion = "Android " + Build.VERSION.RELEASE
                + " (API " + Build.VERSION.SDK_INT + ")";
        if (Build.VERSION.SDK_INT < 34) {
            previewButton.setEnabled(false);
            previewButton.setText("App-window preview unavailable");
            previewCompatibility.setText(
                    "DEVICE COMPATIBILITY: " + androidVersion
                    + ". Selecting one app window requires Android 14 (API 34) or newer. "
                    + "This phone only exposes legacy whole-screen capture to RMUL, "
                    + "which would mirror the RMUL dashboard itself instead of isolating another app. "
                    + "No screen-capture permission prompt will open on this version.");
            previewStatus.setText(
                    "Preview unavailable on this Android version. No permission was requested.");
        } else {
            previewButton.setEnabled(true);
            previewButton.setText("Start live app-window preview");
            previewCompatibility.setText(
                    "DEVICE COMPATIBILITY: " + androidVersion
                    + ". Android's system app-window sharing flow is available; device firmware "
                    + "and app policy can still affect whether a window can be shared.");
            previewStatus.setText(
                    "Preview stopped. Start a session to request Android's screen-sharing consent.");
        }
    }

    private void showPreviewCompatibility() {
        previewStatus.setText(
                "Not supported on Android " + Build.VERSION.RELEASE
                + " (API " + Build.VERSION.SDK_INT + "). Android app-window sharing needs API 34+.");
        Toast.makeText(
                this,
                "This Android version cannot select a single app window for RMUL.",
                Toast.LENGTH_LONG).show();
    }

    private void requestPreviewPermissionsAndStart() {
        if (Build.VERSION.SDK_INT < 34) {
            previewStatus.setText(
                    "App-only preview requires Android 14 or newer. Older Android versions only offer full-screen capture, which can mirror RMUL itself.");
            return;
        }

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_NOTIFICATIONS);
            return;
        }
        launchSystemCaptureConsent();
    }

    private void launchSystemCaptureConsent() {
        MediaProjectionManager manager =
                (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        if (manager == null) {
            previewStatus.setText("Android screen capture is not available on this device.");
            return;
        }

        try {
            startActivityForResult(
                    manager.createScreenCaptureIntent(),
                    REQUEST_CAPTURE);
        } catch (RuntimeException exception) {
            previewStatus.setText("Could not open Android's screen-sharing permission prompt.");
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS) {
            if (grantResults.length == 0
                    || grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(
                        this,
                        "Notifications are off. Android may still show the active capture in system controls.",
                        Toast.LENGTH_LONG).show();
            }
            launchSystemCaptureConsent();
        }
    }

    @Override
    @Deprecated
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode != REQUEST_CAPTURE) return;

        if (resultCode != RESULT_OK || data == null) {
            captureRequested = false;
            updatePreviewUi(false, "Screen sharing was not approved.");
            return;
        }

        Intent serviceIntent = new Intent(this, ScreenPreviewService.class)
                .setAction(ScreenPreviewService.ACTION_START)
                .putExtra(ScreenPreviewService.EXTRA_RESULT_CODE, resultCode)
                .putExtra(ScreenPreviewService.EXTRA_RESULT_DATA, data);

        try {
            startForegroundService(serviceIntent);
            bound = bindService(serviceIntent, previewConnection, Context.BIND_AUTO_CREATE);
            captureRequested = true;
            updatePreviewUi(true, "Starting secure app-window preview…");
        } catch (RuntimeException exception) {
            captureRequested = false;
            updatePreviewUi(false, "Android could not start the preview service.");
        }
    }

    private void attachPreviewSurface() {
        if (!bound || previewService == null || previewSurface == null) return;
        Surface surface = previewSurface.getHolder().getSurface();
        if (surface == null || !surface.isValid()) return;

        Rect frame = previewSurface.getHolder().getSurfaceFrame();
        int width = Math.max(1, frame.width());
        int height = Math.max(1, frame.height());
        int density = getResources().getDisplayMetrics().densityDpi;
        previewService.attachPreviewSurface(surface, width, height, density);
    }

    private void stopPreview() {
        captureRequested = false;
        if (bound && previewService != null) {
            previewService.stopCaptureByUser();
        } else {
            stopService(new Intent(this, ScreenPreviewService.class));
            updatePreviewUi(false, "Preview stopped.");
        }
    }

    private void updatePreviewUi(boolean active, String message) {
        if (previewStatus != null) previewStatus.setText(message);
        if (previewButton != null) previewButton.setText(active ? "Stop live preview" : "Start live preview");
    }

    @Override
    protected void onDestroy() {
        if (isFinishing()) {
            stopPreview();
        }
        if (bound) {
            if (previewService != null) previewService.setListener(null);
            unbindService(previewConnection);
            bound = false;
        }
        super.onDestroy();
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(15), dp(15), dp(15), dp(15));
        panel.setBackground(roundRect(PANEL, 18));
        LinearLayout.LayoutParams panelParams = params(-1, -2);
        panelParams.topMargin = dp(18);
        parent.addView(panel, panelParams);
        return panel;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTextColor(Color.WHITE);
        button.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(Color.rgb(57, 100, 181)));
        return button;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        return view;
    }

    private GradientDrawable roundRect(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
