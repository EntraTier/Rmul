package com.entratier.rmul;

import android.Manifest;
import android.app.Activity;
import android.provider.Settings;
import android.os.Environment;
import android.content.pm.Signature;
import android.content.pm.PackageInfo;
import android.database.Cursor;
import android.app.DownloadManager;
import android.app.AlertDialog;
import android.app.Instrumentation;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.IntentSender;
import android.content.ServiceConnection;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.entratier.rmul.admin.ProvisioningIntents;
import com.entratier.rmul.diagnostics.VirtualizationDiagnosticsActivity;
import com.entratier.rmul.admin.RmulAdminReceiver;
import com.entratier.rmul.preview.ScreenPreviewService;
import com.entratier.rmul.update.GithubReleaseChecker;
import com.entratier.rmul.preview.PreviewPipActivity;

import java.util.ArrayList;
import java.util.Arrays;
import java.io.File;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int REQUEST_CAPTURE = 5101;
    private static final int REQUEST_NOTIFICATIONS = 5102;
    private static final int REQUEST_PROFILE_PROVISIONING = 5103;
    private static final int REQUEST_INSTALL_SOURCE = 5104;
    private static final String UPDATE_PREFS = "rmul_updates";
    private static final String ROBLOX_PACKAGE_NAME = "com.roblox.client";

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
    private Button pipButton;
    private Button updateButton;
    private TextView updateStatus;
    private TextView profileStatus;
    private Button profileButton;
    private Button robloxButton;
    private boolean currentProfileIsOwner;

    private ScreenPreviewService previewService;
    private boolean bound;
    private boolean captureRequested;
    private boolean updateCheckInProgress;
    private String availableUpdateTag;
    private String availableUpdateUrl;
    private String availableReleaseUrl;
    private String downloadedUpdateFileName;

    private final ScreenPreviewService.PreviewListener previewListener = new ScreenPreviewService.PreviewListener() {
        @Override
        public void onPreviewStopped(String reason) {
            runOnUiThread(() -> {
                captureRequested = false;
                updatePreviewUi(false, reason);
            });
        }

        @Override
        public void onCapturedContentVisibilityChanged(boolean visible) {
            runOnUiThread(() -> {
                if (previewStatus == null) return;
                if (visible) {
                    previewStatus.setText("Selected app window is visible to Android. Waiting for preview frames; this does not yet confirm an image is displayed.");
                } else {
                    previewStatus.setText("Selected app window is hidden or covered. Android may stop sending visible frames. Bring the selected app to the foreground; RMUL's dashboard cannot display its live window while RMUL covers it.");
                }
            });
        }

        @Override
        public void onPipPresentationChanged(boolean active) {
            runOnUiThread(() -> {
                if (active) {
                    updatePreviewUi(true, "Floating preview owns the live surface. Dashboard will not replace it.");
                } else if (bound && previewService != null
                        && previewService.isProjectionActive()) {
                    attachPreviewSurface();
                    updatePreviewUi(true, "Floating preview closed. Dashboard preview reattached.");
                }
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
            if (previewService.isPipPresentationActive()) {
                updatePreviewUi(true, "Floating preview owns the live surface. Dashboard will not replace it.");
            } else {
                attachPreviewSurface();
            }
            if (previewService.isProjectionActive()) {
                if (!previewService.isPipPresentationActive()) {
                    updatePreviewUi(true, previewService.isCapturedContentVisible()
                            ? "Capture session active. Waiting for visible app-window frames."
                            : "Capture session active, but Android reports the selected app window is not visible.");
                }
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
        refreshProfileControls();
        loadLocalApps();
        refreshDownloadedUpdateState();
        checkForUpdates(false);
    }

    @Override
    protected void onStart() {
        super.onStart();
        bindExistingPreviewService();
    }

    private void bindExistingPreviewService() {
        if (bound) return;
        Intent serviceIntent = new Intent(this, ScreenPreviewService.class);
        try {
            bound = bindService(serviceIntent, previewConnection, 0);
        } catch (RuntimeException ignored) {
            bound = false;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (launcherApps != null && appList != null) {
            refreshProfileControls();
            loadLocalApps();
        }
        // Returning from PiP may destroy the PiP Surface before this Activity
        // resumes. Reattach the dashboard Surface to the still-running capture.
        if (bound && previewService != null && previewService.isProjectionActive()) {
            if (previewService.isPipPresentationActive()) {
                updatePreviewUi(true, "Floating preview is active. The dashboard will not take over its live surface.");
            } else {
                attachPreviewSurface();
                updatePreviewUi(true, "Capture session active. Dashboard preview reattached.");
            }
        }
        refreshDownloadedUpdateState();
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
        TextView version = text(BuildConfig.VERSION_NAME.toUpperCase(Locale.ROOT), 10, GREEN, true);
        titleRow.addView(version);

        TextView subtitle = text(
                "A local app workspace with an optional live app-window preview.",
                14, MUTED, false);
        LinearLayout.LayoutParams subtitleParams = params(-1, -2);
        subtitleParams.topMargin = dp(3);
        root.addView(subtitle, subtitleParams);

        LinearLayout updateCard = card(root);
        TextView updateHeading = text("APP UPDATES", 11, BLUE, true);
        updateHeading.setLetterSpacing(0.08f);
        updateCard.addView(updateHeading);
        updateStatus = text(
                "Checking GitHub for new test builds…",
                12, MUTED, false);
        LinearLayout.LayoutParams updateStatusParams = params(-1, -2);
        updateStatusParams.topMargin = dp(8);
        updateCard.addView(updateStatus, updateStatusParams);
        updateButton = button("Check for updates");
        LinearLayout.LayoutParams updateButtonParams = params(-1, dp(46));
        updateButtonParams.topMargin = dp(10);
        updateCard.addView(updateButton, updateButtonParams);
        updateButton.setOnClickListener(v -> {
            if (downloadedUpdateFileName != null) {
                installDownloadedUpdate();
            } else if (availableUpdateUrl != null) {
                downloadLatestUpdate();
            } else {
                checkForUpdates(true);
            }
        });

        LinearLayout diagnosticsCard = card(root);
        TextView diagnosticsHeading = text("VIRTUALIZATION RESEARCH", 11, BLUE, true);
        diagnosticsHeading.setLetterSpacing(0.08f);
        diagnosticsCard.addView(diagnosticsHeading);
        TextView diagnosticsExplanation = text(
                "Check this phone's public virtualization signals, RAM, CPU architecture, storage, and graphics before choosing a VM or app-container prototype.",
                12, MUTED, false);
        LinearLayout.LayoutParams diagnosticsExplanationParams = params(-1, -2);
        diagnosticsExplanationParams.topMargin = dp(8);
        diagnosticsCard.addView(diagnosticsExplanation, diagnosticsExplanationParams);
        Button diagnosticsButton = button("Open virtualization capability check");
        LinearLayout.LayoutParams diagnosticsButtonParams = params(-1, dp(48));
        diagnosticsButtonParams.topMargin = dp(10);
        diagnosticsCard.addView(diagnosticsButton, diagnosticsButtonParams);
        diagnosticsButton.setOnClickListener(v ->
                startActivity(new Intent(this, VirtualizationDiagnosticsActivity.class)));

        LinearLayout previewCard = card(root);
        TextView previewHeading = text("LIVE APP WINDOW", 11, BLUE, true);
        previewHeading.setLetterSpacing(0.08f);
        previewCard.addView(previewHeading);

        TextView previewExplanation = text(
                "Open Roblox from the work-profile RMUL copy, return here, then select the Roblox window in Android's screen-sharing prompt. The live picture is view-only; touches are not forwarded.",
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

        FrameLayout previewFrame = new FrameLayout(this);
        previewFrame.setBackgroundColor(Color.BLACK);
        previewSurface = new SurfaceView(this);
        // Keep the SurfaceView itself transparent; its buffer is rendered by
        // the VirtualDisplay and an opaque view background can cover the hole.
        previewFrame.addView(previewSurface,
                new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams surfaceParams = params(-1, dp(220));
        surfaceParams.topMargin = dp(10);
        previewCard.addView(previewFrame, surfaceParams);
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
                    previewService.detachPreviewSurface(holder);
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

        pipButton = button("Open floating preview");
        pipButton.setEnabled(false);
        LinearLayout.LayoutParams pipButtonParams = params(-1, dp(46));
        pipButtonParams.topMargin = dp(8);
        previewCard.addView(pipButton, pipButtonParams);
        pipButton.setOnClickListener(v -> openFloatingPreview());
        configurePreviewCompatibility();

        TextView privacy = text(
                "Privacy: Android asks you to approve every capture. RMUL does not request microphone, accessibility, overlay, or storage access. You can stop sharing from RMUL or Android's screen-sharing indicator.",
                11, MUTED, false);
        LinearLayout.LayoutParams privacyParams = params(-1, -2);
        privacyParams.topMargin = dp(10);
        previewCard.addView(privacy, privacyParams);

        TextView appHeader = text("APPS VISIBLE TO THIS PROFILE", 11, BLUE, true);
        appHeader.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams appHeaderParams = params(-1, -2);
        appHeaderParams.topMargin = dp(24);
        root.addView(appHeader, appHeaderParams);

        TextView appHint = text(
                "RMUL lists only profiles Android exposes to this instance. The work-profile copy lists and opens apps from its own profile.",
                12, MUTED, false);
        LinearLayout.LayoutParams appHintParams = params(-1, -2);
        appHintParams.topMargin = dp(7);
        root.addView(appHint, appHintParams);

        appList = new LinearLayout(this);
        appList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams listParams = params(-1, -2);
        listParams.topMargin = dp(10);
        root.addView(appList, listParams);

        buildProfileCard();

        TextView roadmap = text(
                "A managed work profile is a separate Android user space, not two clients inside one user. Apps may still be stopped by Android or the app itself; RMUL cannot keep them alive 24/7.",
                11, MUTED, false);
        LinearLayout.LayoutParams roadmapParams = params(-1, -2);
        roadmapParams.topMargin = dp(22);
        root.addView(roadmap, roadmapParams);
    }

    private void loadLocalApps() {
        if (appList == null || launcherApps == null) return;
        appList.removeAllViews();

        List<UserHandle> profiles = new ArrayList<>();
        UserHandle currentUser = Process.myUserHandle();
        if (currentProfileIsOwner) {
            // The profile-owner copy only lists and launches apps in its own profile.
            profiles.add(currentUser);
        } else {
            try {
                profiles.addAll(launcherApps.getProfiles());
            } catch (RuntimeException exception) {
                profiles.clear();
            }
            profiles.remove(currentUser);
            profiles.add(0, currentUser);
        }

        for (int profileIndex = 0; profileIndex < profiles.size(); profileIndex++) {
            UserHandle profile = profiles.get(profileIndex);
            boolean isCurrent = currentUser.equals(profile);
            String sectionName = currentProfileIsOwner
                    ? "WORK PROFILE — THIS RMUL COPY"
                    : (isCurrent ? "PERSONAL PROFILE" : "AVAILABLE WORK PROFILE");

            TextView section = text(sectionName, 10, BLUE, true);
            section.setLetterSpacing(0.08f);
            LinearLayout.LayoutParams sectionParams = params(-1, -2);
            sectionParams.topMargin = profileIndex == 0 ? dp(5) : dp(18);
            appList.addView(section, sectionParams);

            List<LauncherActivityInfo> apps;
            try {
                apps = new ArrayList<>(launcherApps.getActivityList(null, profile));
            } catch (SecurityException exception) {
                appList.addView(text(
                        "Android does not allow this RMUL instance to inspect that profile. "
                                + "Open apps from that profile's own app drawer.",
                        12, MUTED, false));
                continue;
            } catch (RuntimeException exception) {
                appList.addView(text(
                        "The app list for this profile is unavailable.",
                        12, MUTED, false));
                continue;
            }

            apps.removeIf(info -> getPackageName().equals(
                    info.getApplicationInfo().packageName));
            apps.sort(Comparator.comparing(
                    info -> info.getLabel().toString().toLowerCase(Locale.ROOT)));

            if (apps.isEmpty()) {
                appList.addView(text(
                        isCurrent
                                ? "No launchable apps were found in this profile."
                                : "No launchable apps are visible in this work profile yet.",
                        12, MUTED, false));
                continue;
            }

            for (LauncherActivityInfo info : apps) {
                addAppRow(info, profile);
            }
        }
    }

    private void addAppRow(LauncherActivityInfo info, UserHandle profile) {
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
                        profile,
                        new Rect(),
                        new Bundle());
            } catch (SecurityException exception) {
                Toast.makeText(
                        this,
                        "Open the app from that profile's own drawer.",
                        Toast.LENGTH_LONG).show();
            } catch (RuntimeException exception) {
                Toast.makeText(
                        this,
                        "Android could not launch that app from this profile.",
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void buildProfileCard() {
        LinearLayout profileCard = card(root);
        TextView heading = text("SECONDARY WORK PROFILE", 11, BLUE, true);
        heading.setLetterSpacing(0.08f);
        profileCard.addView(heading);

        profileStatus = text("Checking whether Android allows work-profile setup…",
                12, MUTED, false);
        LinearLayout.LayoutParams statusParams = params(-1, -2);
        statusParams.topMargin = dp(9);
        profileCard.addView(profileStatus, statusParams);

        profileButton = button("Set up secondary profile");
        LinearLayout.LayoutParams setupParams = params(-1, dp(48));
        setupParams.topMargin = dp(12);
        profileCard.addView(profileButton, setupParams);
        profileButton.setOnClickListener(v -> beginProfileProvisioning());

        robloxButton = button("Install Roblox in this profile");
        LinearLayout.LayoutParams robloxParams = params(-1, dp(48));
        robloxParams.topMargin = dp(12);
        profileCard.addView(robloxButton, robloxParams);
        robloxButton.setVisibility(View.GONE);
        robloxButton.setOnClickListener(v -> installOrOpenRobloxInThisProfile());
    }

    private void refreshProfileControls() {
        if (profileStatus == null || profileButton == null || robloxButton == null) return;

        DevicePolicyManager dpm =
                (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        currentProfileIsOwner = dpm != null && dpm.isProfileOwnerApp(getPackageName());

        profileButton.setVisibility(View.GONE);
        robloxButton.setVisibility(View.GONE);

        if (currentProfileIsOwner) {
            profileStatus.setText(
                    "This is the RMUL copy inside the managed work profile. "
                            + "The app list above belongs to this profile. Install or open Roblox here.");
            robloxButton.setText(isRobloxInstalledInCurrentProfile()
                    ? "Open Roblox in this profile"
                    : "Install Roblox in this profile");
            robloxButton.setVisibility(View.VISIBLE);
            return;
        }

        if (dpm == null) {
            profileStatus.setText(
                    "Android's device-policy service is unavailable. Use the phone's built-in "
                            + "Dual Apps or Work Profile feature, if provided.");
            return;
        }

        if (dpm.isDeviceOwnerApp(getPackageName())) {
            profileStatus.setText(
                    "This RMUL instance already manages the device. It cannot start a second "
                            + "work-profile enrollment from here.");
            return;
        }

        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)) {
            profileStatus.setText(
                    "This phone does not expose Android managed-user support. Use its built-in "
                            + "Dual Apps or Work Profile feature, if available.");
            return;
        }

        if (hasVisibleSecondaryProfile()) {
            profileStatus.setText(
                    "Android already reports a secondary profile. Open RMUL from that profile's "
                            + "own app drawer to install and launch Roblox there. The work-profile "
                            + "copy owns Open for apps in that profile.");
            return;
        }

        UserManager userManager = (UserManager) getSystemService(Context.USER_SERVICE);
        if (userManager != null
                && userManager.hasUserRestriction(UserManager.DISALLOW_ADD_MANAGED_PROFILE)) {
            profileStatus.setText(
                    "The device administrator has blocked adding another managed profile. "
                            + "Use the phone's built-in Dual Apps or Work Profile feature, if available.");
            return;
        }

        Intent provisioningIntent =
                new Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE);
        if (provisioningIntent.resolveActivity(getPackageManager()) == null) {
            profileStatus.setText(
                    "No Android managed-profile setup activity is installed on this phone. "
                            + "Use the phone's built-in Dual Apps or Work Profile feature, if available.");
            return;
        }

        if (!dpm.isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)) {
            profileStatus.setText(
                    "Android reports that managed-profile setup is not currently allowed. "
                            + "The device may already be managed by another administrator, or its "
                            + "manufacturer may block third-party profile owners. Use the phone's "
                            + "built-in Dual Apps or Work Profile tool instead.");
            return;
        }

        profileStatus.setText(
                "Android reports that work-profile provisioning is available. "
                        + "The system setup screen will decide whether this phone permits RMUL "
                        + "to become the profile owner.");
        profileButton.setVisibility(View.VISIBLE);
    }

    private boolean hasVisibleSecondaryProfile() {
        if (launcherApps == null) return false;
        try {
            return launcherApps.getProfiles().size() > 1;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private void beginProfileProvisioning() {
        refreshProfileControls();
        if (profileButton == null || profileButton.getVisibility() != View.VISIBLE) return;

        Intent provisioningIntent = ProvisioningIntents.createManagedProfileIntent(this);
        if (provisioningIntent.resolveActivity(getPackageManager()) == null) {
            profileStatus.setText(
                    "This phone has no managed-profile provisioning activity. "
                            + "Use its built-in Dual Apps or Work Profile option instead.");
            profileButton.setVisibility(View.GONE);
            return;
        }

        try {
            startActivityForResult(provisioningIntent, REQUEST_PROFILE_PROVISIONING);
            profileStatus.setText(
                    "Android's work-profile setup is open. Continue only if you recognise and "
                            + "approve the system setup screens.");
        } catch (SecurityException exception) {
            profileStatus.setText(
                    "Android denied third-party work-profile setup on this phone. "
                            + "Use the phone's built-in Dual Apps or Work Profile feature instead.");
            profileButton.setVisibility(View.GONE);
        } catch (RuntimeException exception) {
            profileStatus.setText(
                    "Android could not start managed-profile setup. This phone may block "
                            + "third-party profile owners; use its built-in Dual Apps or Work Profile feature.");
            profileButton.setVisibility(View.GONE);
        }
    }

    private boolean isRobloxInstalledInCurrentProfile() {
        if (launcherApps == null) return false;
        try {
            return !launcherApps.getActivityList(
                    ROBLOX_PACKAGE_NAME, Process.myUserHandle()).isEmpty();
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private void installOrOpenRobloxInThisProfile() {
        if (!currentProfileIsOwner) {
            profileStatus.setText(
                    "Open RMUL from the work-profile app drawer to install Roblox in that profile.");
            return;
        }

        try {
            List<LauncherActivityInfo> robloxActivities =
                    launcherApps.getActivityList(ROBLOX_PACKAGE_NAME, Process.myUserHandle());
            if (!robloxActivities.isEmpty()) {
                LauncherActivityInfo roblox = robloxActivities.get(0);
                launcherApps.startMainActivity(
                        roblox.getComponentName(),
                        Process.myUserHandle(),
                        new Rect(),
                        new Bundle());
                return;
            }
        } catch (SecurityException exception) {
            profileStatus.setText(
                    "Android did not allow RMUL to open Roblox. Open Roblox from this work "
                            + "profile's own app drawer.");
            return;
        } catch (RuntimeException exception) {
            // Continue to the app-store shortcut below.
        }

        if (Build.VERSION.SDK_INT >= 35) {
            try {
                IntentSender market = launcherApps.getAppMarketActivityIntent(
                        ROBLOX_PACKAGE_NAME, Process.myUserHandle());
                if (market == null) {
                    showManagedPlayAccountRequirement();
                    return;
                }
                startIntentSender(market, null, 0, 0, 0);
                profileStatus.setText(
                        "The work-profile app store opened. Find Roblox and install it in this profile.");
                return;
            } catch (IntentSender.SendIntentException | RuntimeException exception) {
                showManagedPlayAccountRequirement();
                return;
            }
        }

        Intent marketIntent = new Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=" + ROBLOX_PACKAGE_NAME));
        if (marketIntent.resolveActivity(getPackageManager()) != null) {
            try {
                startActivity(marketIntent);
                profileStatus.setText(
                        "The work-profile app store opened. Install Roblox in this profile.");
            } catch (RuntimeException exception) {
                showManagedPlayAccountRequirement();
            }
        } else {
            showManagedPlayAccountRequirement();
        }
    }

    private void showManagedPlayAccountRequirement() {
        profileStatus.setText(
                "No app store is available in this work profile. Add or enable a managed "
                        + "Google Play account in the work profile, then install Roblox there. "
                        + "RMUL does not copy Play services or account logins.");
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

        if (requestCode == REQUEST_INSTALL_SOURCE) {
            if (Build.VERSION.SDK_INT >= 26
                    && getPackageManager().canRequestPackageInstalls()) {
                installDownloadedUpdate();
            } else if (updateStatus != null) {
                updateStatus.setText("Allow RMUL to install this downloaded update, then tap Install update again.");
            }
            return;
        }

        if (requestCode == REQUEST_PROFILE_PROVISIONING) {
            if (resultCode == RESULT_OK) {
                profileStatus.setText(
                        "Android accepted the provisioning step. The work profile will appear " +
                        "only after the system finishes setup and enables it.");
            } else {
                profileStatus.setText(
                        "Work-profile setup was canceled or rejected by Android. " +
                        "This phone may only allow its built-in Dual Apps or Work Profile tool.");
            }
            refreshProfileControls();
            loadLocalApps();
            return;
        }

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
        previewService.attachPreviewSurface(previewSurface.getHolder(), width, height, density);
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
        if (previewButton != null) {
            previewButton.setText(active ? "Stop live preview" : "Start live preview");
        }
        if (pipButton != null) {
            pipButton.setEnabled(active);
            pipButton.setText(active ? "Open floating preview" : "Start preview to enable floating view");
        }
    }

    private void checkForUpdates(boolean manual) {
        if (updateCheckInProgress) return;
        updateCheckInProgress = true;
        if (updateStatus != null) {
            updateStatus.setText("Checking GitHub for the latest RMUL test build…");
        }
        if (updateButton != null) {
            updateButton.setEnabled(false);
            updateButton.setText("Checking…");
        }

        GithubReleaseChecker.checkLatest((release, error) -> {
            updateCheckInProgress = false;
            if (updateButton == null || updateStatus == null) return;
            updateButton.setEnabled(true);
            if (error != null) {
                updateStatus.setText("Could not check GitHub: " + error
                        + ". Check your internet connection and try again.");
                updateButton.setText("Check again");
                return;
            }
            if (release == null) {
                availableUpdateTag = null;
                availableUpdateUrl = null;
                availableReleaseUrl = null;
                updateStatus.setText("You're running the latest published RMUL test build ( "
                        + BuildConfig.VERSION_NAME + " ).");
                updateButton.setText("Check again");
                return;
            }

            availableUpdateTag = release.tag;
            availableUpdateUrl = release.apkUrl;
            availableReleaseUrl = release.pageUrl;
            updateStatus.setText("New test build available: " + release.tag
                    + ". Download it when you're ready to test.");
            updateButton.setText("Download " + release.tag);
        });
    }

    private void downloadLatestUpdate() {
        if (availableUpdateUrl == null || availableUpdateTag == null) return;
        DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        if (manager == null) {
            updateStatus.setText("Android's download service is unavailable.");
            return;
        }

        try {
            String safeTag = availableUpdateTag.replaceAll("[^A-Za-z0-9._-]", "_");
            String fileName = "rmul-" + safeTag + ".apk";
            DownloadManager.Request request =
                    new DownloadManager.Request(Uri.parse(availableUpdateUrl));
            request.setTitle("RMUL update " + availableUpdateTag);
            request.setDescription("Downloading the RMUL test APK from GitHub Releases.");
            request.setMimeType("application/vnd.android.package-archive");
            request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalFilesDir(
                    this, Environment.DIRECTORY_DOWNLOADS, fileName);

            long downloadId = manager.enqueue(request);
            getSharedPreferences(UPDATE_PREFS, MODE_PRIVATE).edit()
                    .putLong("download_id", downloadId)
                    .putString("download_tag", availableUpdateTag)
                    .putString("download_file", fileName)
                    .apply();
            downloadedUpdateFileName = null;
            updateButton.setEnabled(false);
            updateButton.setText("Downloading…");
            updateStatus.setText("Downloading " + availableUpdateTag
                    + ". Android will show a notification when the download finishes.");
        } catch (RuntimeException exception) {
            updateStatus.setText("Could not start the update download: "
                    + exception.getClass().getSimpleName());
            updateButton.setEnabled(true);
            updateButton.setText("Retry download");
        }
    }

    private void refreshDownloadedUpdateState() {
        if (updateStatus == null || updateButton == null) return;
        android.content.SharedPreferences preferences =
                getSharedPreferences(UPDATE_PREFS, MODE_PRIVATE);
        long downloadId = preferences.getLong("download_id", -1L);
        String tag = preferences.getString("download_tag", null);
        String fileName = preferences.getString("download_file", null);
        if (downloadId < 0 || tag == null || fileName == null) return;

        if (tag.equals("v" + BuildConfig.VERSION_NAME)
                || tag.equals(BuildConfig.VERSION_NAME)) {
            preferences.edit().clear().apply();
            downloadedUpdateFileName = null;
            return;
        }

        DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        if (manager == null) return;
        DownloadManager.Query query = new DownloadManager.Query().setFilterById(downloadId);
        try (Cursor cursor = manager.query(query)) {
            if (cursor == null || !cursor.moveToFirst()) return;
            int statusColumn = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
            if (statusColumn < 0) return;
            int status = cursor.getInt(statusColumn);

            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                File directory = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                File apk = directory == null ? null : new File(directory, fileName);
                if (apk == null || !apk.isFile()) {
                    updateStatus.setText("The downloaded APK could not be found. Download it again.");
                    updateButton.setEnabled(true);
                    updateButton.setText("Check for updates");
                    return;
                }
                downloadedUpdateFileName = fileName;
                updateStatus.setText("Download complete: " + tag
                        + ". Tap Install update to open Android's installer.");
                updateButton.setEnabled(true);
                updateButton.setText("Install update");
            } else if (status == DownloadManager.STATUS_FAILED) {
                updateStatus.setText("The update download failed. Tap Check again to retry.");
                updateButton.setEnabled(true);
                updateButton.setText("Check again");
                preferences.edit().clear().apply();
            } else {
                updateStatus.setText("Downloading " + tag + "…");
                updateButton.setEnabled(false);
                updateButton.setText("Downloading…");
            }
        } catch (RuntimeException exception) {
            updateStatus.setText("Could not read the update download status.");
        }
    }

    private void installDownloadedUpdate() {
        if (downloadedUpdateFileName == null) {
            refreshDownloadedUpdateState();
            if (downloadedUpdateFileName == null) return;
        }

        File directory = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        File apk = directory == null ? null : new File(directory, downloadedUpdateFileName);
        if (apk == null || !apk.isFile()) {
            updateStatus.setText("The update APK is missing. Check for updates and download it again.");
            downloadedUpdateFileName = null;
            return;
        }

        if (!hasSameSigningCertificate(apk)) {
            new AlertDialog.Builder(this)
                    .setTitle("Update signing key changed")
                    .setMessage("Android only allows an in-place app update when the APK is signed " +
                            "with the same signing certificate as the installed RMUL. This test APK " +
                            "has a different certificate, so Android will reject it as an update. " +
                            "Do not uninstall RMUL unless you are prepared to set it up again. " +
                            "The release page is available for inspection.")
                    .setPositiveButton("View GitHub release", (dialog, which) -> openAvailableReleasePage())
                    .setNegativeButton("Close", null)
                    .show();
            return;
        }

        if (Build.VERSION.SDK_INT >= 26
                && !getPackageManager().canRequestPackageInstalls()) {
            updateStatus.setText("Allow RMUL to install updates from this source in Android Settings.");
            try {
                Intent settings = new Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName()));
                startActivityForResult(settings, REQUEST_INSTALL_SOURCE);
            } catch (RuntimeException exception) {
                updateStatus.setText("Could not open Android's install-permission settings.");
            }
            return;
        }

        DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        android.content.SharedPreferences preferences =
                getSharedPreferences(UPDATE_PREFS, MODE_PRIVATE);
        long downloadId = preferences.getLong("download_id", -1L);
        Uri apkUri = manager == null ? null : manager.getUriForDownloadedFile(downloadId);
        if (apkUri == null) {
            updateStatus.setText("Android could not locate the downloaded APK. Download it again.");
            return;
        }

        Intent install = new Intent(Intent.ACTION_VIEW);
        install.setDataAndType(apkUri, "application/vnd.android.package-archive");
        install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(install);
        } catch (RuntimeException exception) {
            updateStatus.setText("Android could not open the package installer: "
                    + exception.getClass().getSimpleName());
        }
    }

    private boolean hasSameSigningCertificate(File apkFile) {
        try {
            PackageManager manager = getPackageManager();
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo installed = manager.getPackageInfo(
                        getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                PackageInfo archive = manager.getPackageArchiveInfo(
                        apkFile.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
                if (installed == null || archive == null
                        || installed.signingInfo == null || archive.signingInfo == null
                        || !getPackageName().equals(archive.packageName)) {
                    return false;
                }
                Signature[] installedSigners =
                        installed.signingInfo.getApkContentsSigners();
                Signature[] archiveSigners =
                        archive.signingInfo.getApkContentsSigners();
                return Arrays.equals(installedSigners, archiveSigners);
            }

            PackageInfo installed = manager.getPackageInfo(
                    getPackageName(), PackageManager.GET_SIGNATURES);
            PackageInfo archive = manager.getPackageArchiveInfo(
                    apkFile.getAbsolutePath(), PackageManager.GET_SIGNATURES);
            return archive != null && getPackageName().equals(archive.packageName)
                    && Arrays.equals(installed.signatures, archive.signatures);
        } catch (Exception exception) {
            return false;
        }
    }

    private void openAvailableReleasePage() {
        String page = availableReleaseUrl;
        if (page == null) {
            page = "https://github.com/EntraTier/Rmul/releases";
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(page)));
        } catch (RuntimeException ignored) {
            updateStatus.setText("Could not open the GitHub release page.");
        }
    }

    private void openFloatingPreview() {
        if (!bound || previewService == null || !previewService.isProjectionActive()) {
            updatePreviewUi(false, "Start the live preview before opening its floating window.");
            return;
        }
        try {
            startActivity(new Intent(this, PreviewPipActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP));
        } catch (RuntimeException exception) {
            updatePreviewUi(true, "Android could not open the floating preview window.");
        }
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
