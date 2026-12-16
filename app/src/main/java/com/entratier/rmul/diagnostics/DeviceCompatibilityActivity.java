package com.entratier.rmul.diagnostics;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.UserManager;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import android.content.pm.LauncherApps;

import com.entratier.rmul.instance.RobloxInstanceManager;
import com.entratier.rmul.profile.ProfileManager;
import com.entratier.rmul.profile.WorkProfileSetup;

import java.util.Locale;

/** Compatibility information for the local Android-profile instance manager. */
public final class DeviceCompatibilityActivity extends Activity {
    private static final int BACKGROUND = Color.rgb(10, 15, 29);
    private static final int PANEL = Color.rgb(22, 30, 49);
    private static final int TEXT = Color.rgb(242, 246, 255);
    private static final int MUTED = Color.rgb(163, 178, 204);
    private static final int BLUE = Color.rgb(128, 169, 255);

    private LinearLayout root;
    private TextView report;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(28));
        scroll.addView(root);
        setContentView(scroll);

        TextView eyebrow = text("RMUL  /  DEVICE COMPATIBILITY", 10, BLUE, true);
        root.addView(eyebrow);
        TextView title = text("Profile compatibility", 28, TEXT, true);
        LinearLayout.LayoutParams titleParams = params(-1, -2);
        titleParams.topMargin = dp(8);
        root.addView(title, titleParams);

        TextView intro = text(
                "This report checks the Android profiles and Roblox installations exposed to this RMUL copy. It does not certify simultaneous gameplay.",
                13, MUTED, false);
        LinearLayout.LayoutParams introParams = params(-1, -2);
        introParams.topMargin = dp(8);
        root.addView(intro, introParams);

        LinearLayout reportCard = card();
        report = text("Checking device…", 12, TEXT, false);
        report.setTypeface(Typeface.MONOSPACE);
        report.setTextIsSelectable(true);
        reportCard.addView(report);

        Button refresh = button("Refresh compatibility report");
        LinearLayout.LayoutParams refreshParams = params(-1, dp(48));
        refreshParams.topMargin = dp(12);
        reportCard.addView(refresh, refreshParams);
        refresh.setOnClickListener(v -> refreshReport());

        Button back = button("Back to RMUL");
        LinearLayout.LayoutParams backParams = params(-1, dp(48));
        backParams.topMargin = dp(8);
        reportCard.addView(back, backParams);
        back.setOnClickListener(v -> finish());

        refreshReport();
    }

    private void refreshReport() {
        LauncherApps launcherApps =
                (LauncherApps) getSystemService(Context.LAUNCHER_APPS_SERVICE);
        UserManager userManager = (UserManager) getSystemService(Context.USER_SERVICE);
        ProfileManager profileManager = new ProfileManager(launcherApps, userManager);
        ProfileManager.Discovery profiles = profileManager.discover();
        RobloxInstanceManager.DiscoveryResult instances =
                new RobloxInstanceManager(launcherApps, profileManager).discover();
        WorkProfileSetup.Status setup = WorkProfileSetup.inspect(this, launcherApps);

        ActivityManager activityManager =
                (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        if (activityManager != null) activityManager.getMemoryInfo(memory);

        StringBuilder out = new StringBuilder();
        out.append("DEVICE\n");
        out.append("Manufacturer: ").append(Build.MANUFACTURER).append('\n');
        out.append("Model: ").append(Build.MODEL).append('\n');
        out.append("Android: ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        out.append("Supported ABIs: ");
        if (Build.SUPPORTED_ABIS == null || Build.SUPPORTED_ABIS.length == 0) {
            out.append("unknown\n");
        } else {
            for (int i = 0; i < Build.SUPPORTED_ABIS.length; i++) {
                if (i > 0) out.append(", ");
                out.append(Build.SUPPORTED_ABIS[i]);
            }
            out.append('\n');
        }

        out.append("\nMEMORY (SYSTEM SNAPSHOT)\n");
        out.append("Android-reported total RAM: ").append(formatMb(memory.totalMem)).append('\n');
        out.append("Currently available RAM: ").append(formatMb(memory.availMem)).append('\n');
        out.append("Low-RAM device flag: ")
                .append(activityManager != null && activityManager.isLowRamDevice() ? "yes" : "no")
                .append('\n');

        out.append("\nANDROID PROFILES\n");
        out.append("Accessible profiles: ").append(profiles.getProfiles().size()).append('\n');
        out.append(profiles.getMessage()).append('\n');

        out.append("\nROBLOX DISCOVERY\n");
        out.append("Package: ").append(RobloxInstanceManager.ROBLOX_PACKAGE_NAME).append('\n');
        out.append("Profiles checked: ").append(instances.getInstances().size()).append('\n');
        out.append("Installations detected: ").append(instances.getInstalledCount()).append('\n');
        for (int i = 0; i < instances.getInstances().size(); i++) {
            com.entratier.rmul.instance.RobloxInstance item =
                    instances.getInstances().get(i);
            out.append("- ").append(item.getDisplayName())
                    .append(" / ").append(item.getProfileLabel())
                    .append(": ").append(item.getStatus().name()).append('\n');
        }

        out.append("\nWORK PROFILE SETUP\n");
        out.append(setup.getMessage()).append('\n');

        out.append("\nLIMITATIONS\n");
        out.append("Detected and launchable installations are not proof of simultaneous gameplay.\n");
        out.append("Android may pause or stop background apps and may pause a managed profile.\n");
        out.append("A work-profile RMUL copy can see only the profile Android exposes to that copy.\n");
        out.append("No virtual Android device, cloud phone, app cloning, or background execution guarantee is provided.\n");
        out.append("Physical-device results are required before simultaneous-use support can be claimed.\n");

        report.setText(out.toString());
    }

    private String formatMb(long bytes) {
        if (bytes <= 0) return "unavailable";
        return String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024.0));
    }

    private LinearLayout card() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(16), dp(16), dp(16));
        panel.setBackgroundColor(PANEL);
        LinearLayout.LayoutParams panelParams = params(-1, -2);
        panelParams.topMargin = dp(16);
        root.addView(panel, panelParams);
        return panel;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextColor(TEXT);
        return button;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
