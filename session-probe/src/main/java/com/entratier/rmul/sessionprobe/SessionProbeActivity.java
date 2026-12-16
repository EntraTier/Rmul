package com.entratier.rmul.sessionprobe;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Debug;
import android.os.Bundle;
import android.os.Process;
import android.os.UserManager;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;
import java.util.UUID;

/**
 * RMUL Session Probe.
 *
 * A harmless test app for measuring OS-managed profile data separation.
 * It does not virtualize, clone, hook, or modify other applications.
 */
public final class SessionProbeActivity extends Activity {
    private static final String PREFS = "session_probe_state";
    private static final String KEY_INSTANCE_ID = "instance_id";
    private static final String KEY_COUNTER = "counter";

    private static final int BG = Color.rgb(10, 15, 29);
    private static final int PANEL = Color.rgb(22, 30, 49);
    private static final int WHITE = Color.rgb(242, 246, 255);
    private static final int MUTED = Color.rgb(163, 178, 204);
    private static final int BLUE = Color.rgb(128, 169, 255);
    private static final int GREEN = Color.rgb(126, 220, 176);

    private SharedPreferences preferences;
    private TextView profileValue;
    private TextView instanceValue;
    private TextView counterValue;
    private TextView reportValue;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        ensureInstanceId();
        buildScreen();
        refreshReport();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (preferences != null) refreshReport();
    }

    private void ensureInstanceId() {
        if (preferences.getString(KEY_INSTANCE_ID, null) == null) {
            preferences.edit()
                    .putString(KEY_INSTANCE_ID, UUID.randomUUID().toString())
                    .putInt(KEY_COUNTER, 0)
                    .apply();
        }
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(25), dp(20), dp(28));
        scroll.addView(root);
        setContentView(scroll);

        TextView eyebrow = text("ENTRATIER  /  ISOLATION TEST", 10, BLUE, true);
        eyebrow.setLetterSpacing(0.12f);
        root.addView(eyebrow);

        TextView title = text("RMUL Session Probe", 27, WHITE, true);
        LinearLayout.LayoutParams titleParams = params(-1, -2);
        titleParams.topMargin = dp(7);
        root.addView(title, titleParams);

        TextView subtitle = text(
                "A tiny test app that checks whether Android keeps this app's private data separate between profiles.",
                13, MUTED, false);
        LinearLayout.LayoutParams subtitleParams = params(-1, -2);
        subtitleParams.topMargin = dp(8);
        root.addView(subtitle, subtitleParams);

        LinearLayout statusCard = card(root);
        TextView statusHeading = text("CURRENT ANDROID PROFILE", 11, BLUE, true);
        statusHeading.setLetterSpacing(0.08f);
        statusCard.addView(statusHeading);
        profileValue = text("", 17, GREEN, true);
        LinearLayout.LayoutParams profileParams = params(-1, -2);
        profileParams.topMargin = dp(9);
        statusCard.addView(profileValue, profileParams);

        LinearLayout dataCard = card(root);
        TextView dataHeading = text("PROFILE-LOCAL APP DATA", 11, BLUE, true);
        dataHeading.setLetterSpacing(0.08f);
        dataCard.addView(dataHeading);

        instanceValue = text("", 12, WHITE, false);
        instanceValue.setTypeface(Typeface.MONOSPACE);
        LinearLayout.LayoutParams instanceParams = params(-1, -2);
        instanceParams.topMargin = dp(10);
        dataCard.addView(instanceValue, instanceParams);

        counterValue = text("", 22, GREEN, true);
        LinearLayout.LayoutParams counterParams = params(-1, -2);
        counterParams.topMargin = dp(13);
        dataCard.addView(counterValue, counterParams);

        Button increment = button("Increment this profile's counter");
        LinearLayout.LayoutParams incrementParams = params(-1, dp(49));
        incrementParams.topMargin = dp(14);
        dataCard.addView(increment, incrementParams);
        increment.setOnClickListener(v -> {
            int next = preferences.getInt(KEY_COUNTER, 0) + 1;
            preferences.edit().putInt(KEY_COUNTER, next).apply();
            refreshReport();
        });

        Button reset = button("Reset this profile's test data");
        LinearLayout.LayoutParams resetParams = params(-1, dp(46));
        resetParams.topMargin = dp(8);
        dataCard.addView(reset, resetParams);
        reset.setOnClickListener(v -> {
            preferences.edit().clear().apply();
            ensureInstanceId();
            refreshReport();
            Toast.makeText(this,
                    "Only this profile's Session Probe data was reset.",
                    Toast.LENGTH_LONG).show();
        });

        LinearLayout reportCard = card(root);
        TextView reportHeading = text("DEVICE REPORT", 11, BLUE, true);
        reportHeading.setLetterSpacing(0.08f);
        reportCard.addView(reportHeading);
        reportValue = text("", 12, WHITE, false);
        reportValue.setTypeface(Typeface.MONOSPACE);
        reportValue.setTextIsSelectable(true);
        LinearLayout.LayoutParams reportParams = params(-1, -2);
        reportParams.topMargin = dp(9);
        reportCard.addView(reportValue, reportParams);

        Button copy = button("Copy report");
        LinearLayout.LayoutParams copyParams = params(-1, dp(46));
        copyParams.topMargin = dp(10);
        reportCard.addView(copy, copyParams);
        copy.setOnClickListener(v -> copyReport());

        TextView instructions = text(
                "TEST PROCEDURE\n"
                        + "1. Install this same APK in your personal profile and work profile.\n"
                        + "2. Open the personal copy and increment its counter a few times. Copy its report.\n"
                        + "3. Open the work-profile copy and compare the instance ID and counter.\n"
                        + "4. The IDs and counters should be independent. Reset affects only the profile running this copy.\n"
                        + "5. Close and reopen each copy to check that its counter persists.\n"
                        + "6. Compare total/available RAM and process PSS in the copied reports. PSS is a changing snapshot, not a fixed VM memory requirement.\n\n"
                        + "This verifies Android profile-level app-data isolation only. It is not a full Android VM and does not run other apps inside this app.",
                12, MUTED, false);
        LinearLayout.LayoutParams instructionsParams = params(-1, -2);
        instructionsParams.topMargin = dp(16);
        root.addView(instructions, instructionsParams);
    }

    private void refreshReport() {
        if (profileValue == null) return;

        UserManager userManager = (UserManager) getSystemService(Context.USER_SERVICE);
        boolean managedProfile = userManager != null
                && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                && userManager.isManagedProfile();
        boolean systemUser = userManager != null
                && Build.VERSION.SDK_INT >= 24
                && userManager.isSystemUser();

        String profileLabel = managedProfile
                ? "Managed work profile"
                : (systemUser ? "Primary personal profile" : "Other Android user");

        String instanceId = preferences.getString(KEY_INSTANCE_ID, "missing");
        int counter = preferences.getInt(KEY_COUNTER, 0);

        profileValue.setText(profileLabel);
        instanceValue.setText("Instance ID:\n" + instanceId
                + "\n\nApp data directory:\n" + getFilesDir().getAbsolutePath());
        counterValue.setText("Counter: " + counter);

        ActivityManager activityManager =
                (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo memoryInfo = new ActivityManager.MemoryInfo();
        if (activityManager != null) activityManager.getMemoryInfo(memoryInfo);

        long processPssBytes = -1L;
        long processPrivateDirtyBytes = -1L;
        try {
            Debug.MemoryInfo processMemoryInfo = new Debug.MemoryInfo();
            Debug.getMemoryInfo(processMemoryInfo);
            processPssBytes = processMemoryInfo.getTotalPss() * 1024L;
            processPrivateDirtyBytes = processMemoryInfo.getTotalPrivateDirty() * 1024L;
        } catch (RuntimeException ignored) {
            // Memory accounting is best-effort and may be unavailable on some builds.
        }

        StringBuilder report = new StringBuilder();
        report.append("RMUL SESSION PROBE\n");
        report.append("Profile: ").append(profileLabel).append('\n');
        report.append("Instance ID: ").append(instanceId).append('\n');
        report.append("Counter: ").append(counter).append('\n');
        report.append("Package: ").append(getPackageName()).append('\n');
        report.append("Process UID: ").append(Process.myUid()).append('\n');
        report.append("Android: ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        report.append("Device: ").append(Build.MANUFACTURER).append(' ')
                .append(Build.MODEL).append('\n');
        report.append("ABIs: ").append(join(Build.SUPPORTED_ABIS)).append('\n');
        report.append("Android-reported total RAM: ")
                .append(formatMb(memoryInfo.totalMem)).append('\n');
        report.append("Currently available system RAM: ")
                .append(formatMb(memoryInfo.availMem)).append('\n');
        report.append("App Java heap class (approximate per-app heap limit): ")
                .append(activityManager == null ? "unknown" : activityManager.getMemoryClass() + " MB")
                .append('\n');
        report.append("Probe process PSS: ").append(formatMb(processPssBytes)).append('\n');
        report.append("Probe process private dirty memory: ")
                .append(formatMb(processPrivateDirtyBytes)).append('\n');
        report.append("App data directory: ").append(getFilesDir().getAbsolutePath()).append('\n');
        report.append("Report time: ").append(new java.text.SimpleDateFormat(
                "yyyy-MM-dd HH:mm:ss z", Locale.getDefault()).format(new java.util.Date()));

        reportValue.setText(report.toString());
    }

    private void copyReport() {
        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) {
            Toast.makeText(this, "Clipboard is unavailable.", Toast.LENGTH_SHORT).show();
            return;
        }
        clipboard.setPrimaryClip(ClipData.newPlainText(
                "RMUL Session Probe report",
                reportValue == null ? "" : reportValue.getText()));
        Toast.makeText(this, "Report copied.", Toast.LENGTH_SHORT).show();
    }

    private static String join(String[] values) {
        if (values == null || values.length == 0) return "unknown";
        StringBuilder out = new StringBuilder();
        for (String value : values) {
            if (out.length() > 0) out.append(", ");
            out.append(value);
        }
        return out.toString();
    }

    private static String formatMb(long bytes) {
        if (bytes <= 0) return "unknown";
        return String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024.0));
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(15), dp(16), dp(15));
        GradientDrawable background = new GradientDrawable();
        background.setColor(PANEL);
        background.setCornerRadius(dp(17));
        panel.setBackground(background);
        LinearLayout.LayoutParams cardParams = params(-1, -2);
        cardParams.topMargin = dp(14);
        parent.addView(panel, cardParams);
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
        Button control = new Button(this);
        control.setText(label);
        control.setAllCaps(false);
        control.setTextSize(14);
        control.setTextColor(WHITE);
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.rgb(49, 72, 112));
        background.setCornerRadius(dp(12));
        control.setBackground(background);
        return control;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
