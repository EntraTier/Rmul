package com.entratier.rmul.diagnostics;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.Arrays;
import java.util.Locale;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Read-only device capability report for the RMUL virtualization research spike.
 *
 * This screen deliberately uses public Android APIs only. It does not attempt to
 * start a VM, inspect hidden services, obtain root, or request privileged permissions.
 */
public final class VirtualizationDiagnosticsActivity extends Activity {
    private static final int BG = Color.rgb(10, 15, 29);
    private static final int PANEL = Color.rgb(22, 30, 49);
    private static final int WHITE = Color.rgb(242, 246, 255);
    private static final int MUTED = Color.rgb(163, 178, 204);
    private static final int BLUE = Color.rgb(128, 169, 255);
    private static final int GREEN = Color.rgb(126, 220, 176);
    private static final int AMBER = Color.rgb(255, 198, 110);
    private static final long GIB = 1024L * 1024L * 1024L;
    private static final String AVF_FEATURE = "android.software.virtualization_framework";
    private static final String VM_PERMISSION = "android.permission.MANAGE_VIRTUAL_MACHINE";

    private TextView summaryView;
    private TextView reportView;
    private TextView gpuView;
    private GLSurfaceView glProbe;
    private String reportBody = "";
    private String gpuDetails = "OpenGL renderer: waiting for the graphics probe.";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(28));
        scroll.addView(root);
        setContentView(scroll);

        TextView eyebrow = text("RMUL  /  RESEARCH TOOLS", 10, BLUE, true);
        eyebrow.setLetterSpacing(0.12f);
        root.addView(eyebrow);

        TextView title = text("Virtualization check", 28, WHITE, true);
        LinearLayout.LayoutParams titleParams = params(-1, -2);
        titleParams.topMargin = dp(7);
        root.addView(title, titleParams);

        TextView intro = text(
                "Read-only device diagnostics. This checks public capability signals; it does not install, launch, or emulate another Android system.",
                13, MUTED, false);
        LinearLayout.LayoutParams introParams = params(-1, -2);
        introParams.topMargin = dp(7);
        root.addView(intro, introParams);

        LinearLayout statusCard = card(root);
        summaryView = text("Running checks…", 15, GREEN, true);
        statusCard.addView(summaryView);

        LinearLayout gpuCard = card(root);
        TextView gpuHeading = text("GRAPHICS", 11, BLUE, true);
        gpuHeading.setLetterSpacing(0.08f);
        gpuCard.addView(gpuHeading);
        gpuView = text(gpuDetails, 12, MUTED, false);
        LinearLayout.LayoutParams gpuTextParams = params(-1, -2);
        gpuTextParams.topMargin = dp(8);
        gpuCard.addView(gpuView, gpuTextParams);

        // A tiny, low-cost EGL surface lets Android report the actual GL renderer.
        glProbe = new GLSurfaceView(this);
        glProbe.setEGLContextClientVersion(2);
        glProbe.setRenderer(new GLSurfaceView.Renderer() {
            @Override
            public void onSurfaceCreated(GL10 gl, EGLConfig config) {
                final String vendor = safeGlString(gl, GL10.GL_VENDOR);
                final String renderer = safeGlString(gl, GL10.GL_RENDERER);
                final String version = safeGlString(gl, GL10.GL_VERSION);
                runOnUiThread(() -> {
                    gpuDetails = "OpenGL vendor: " + vendor
                            + "\nGPU renderer: " + renderer
                            + "\nOpenGL version: " + version;
                    if (gpuView != null) gpuView.setText(gpuDetails);
                    refreshReport();
                });
            }

            @Override
            public void onSurfaceChanged(GL10 gl, int width, int height) {
                // No drawing is required for a read-only renderer query.
            }

            @Override
            public void onDrawFrame(GL10 gl) {
                // Intentionally empty.
            }
        });
        glProbe.setLayoutParams(params(-1, dp(2)));
        glProbe.setAlpha(0.02f);
        root.addView(glProbe);

        LinearLayout actions = card(root);
        Button run = button("Run checks again");
        actions.addView(run, params(-1, dp(48)));
        run.setOnClickListener(v -> runChecks());

        Button copy = button("Copy diagnostic report");
        LinearLayout.LayoutParams copyParams = params(-1, dp(48));
        copyParams.topMargin = dp(8);
        actions.addView(copy, copyParams);
        copy.setOnClickListener(v -> copyReport());

        Button back = button("Back to RMUL");
        LinearLayout.LayoutParams backParams = params(-1, dp(48));
        backParams.topMargin = dp(8);
        actions.addView(back, backParams);
        back.setOnClickListener(v -> finish());

        LinearLayout reportCard = card(root);
        TextView reportHeading = text("DEVICE REPORT", 11, BLUE, true);
        reportHeading.setLetterSpacing(0.08f);
        reportCard.addView(reportHeading);
        reportView = text("", 12, WHITE, false);
        reportView.setTextIsSelectable(true);
        reportView.setTypeface(android.graphics.Typeface.MONOSPACE);
        LinearLayout.LayoutParams reportParams = params(-1, -2);
        reportParams.topMargin = dp(10);
        reportCard.addView(reportView, reportParams);

        TextView footer = text(
                "No root access, hidden API, VM startup, app cloning, or Roblox modification is performed by this check.",
                11, MUTED, false);
        LinearLayout.LayoutParams footerParams = params(-1, -2);
        footerParams.topMargin = dp(12);
        root.addView(footer, footerParams);

        runChecks();
    }

    private void runChecks() {
        try {
            PackageManager pm = getPackageManager();
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
            if (am != null) am.getMemoryInfo(memory);

            long totalRam = memory.totalMem;
            long availableRam = memory.availMem;
            long maxHeap = Runtime.getRuntime().maxMemory();
            int cores = Runtime.getRuntime().availableProcessors();

            String[] abis = Build.SUPPORTED_ABIS == null
                    ? new String[0] : Build.SUPPORTED_ABIS;
            boolean arm64 = Arrays.asList(abis).contains("arm64-v8a");
            boolean managedUsers = pm.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS);
            boolean pictureInPicture = pm.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);
            boolean avfFeature = pm.hasSystemFeature(AVF_FEATURE);
            boolean vmPermissionGranted = Build.VERSION.SDK_INT >= 23
                    && checkSelfPermission(VM_PERMISSION) == PackageManager.PERMISSION_GRANTED;
            boolean lowRamDevice = am != null && am.isLowRamDevice();

            Configuration configuration = getResources().getConfiguration();
            String locale = configuration.locale == null
                    ? "unknown" : configuration.locale.toString();

            ActivityManager activityManager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            String glesVersion = "unknown";
            if (activityManager != null) {
                android.content.pm.ConfigurationInfo info =
                        activityManager.getDeviceConfigurationInfo();
                if (info != null && info.reqGlEsVersion != 0) {
                    glesVersion = formatGlEsVersion(info.reqGlEsVersion);
                }
            }

            long freeStorage = -1L;
            try {
                StatFs stat = new StatFs(Environment.getDataDirectory().getAbsolutePath());
                freeStorage = stat.getAvailableBlocksLong() * stat.getBlockSizeLong();
            } catch (RuntimeException ignored) {
                // Storage metrics are optional and may be unavailable on some devices.
            }

            String manufacturer = Build.MANUFACTURER == null ? "unknown" : Build.MANUFACTURER;
            String model = Build.MODEL == null ? "unknown" : Build.MODEL;
            String device = (manufacturer + " " + model).trim();
            String abiText = abis.length == 0 ? "unknown" : join(abis, ", ");

            String ramClass;
            if (totalRam >= 5L * GIB) {
                ramClass = "6 GB-class or higher (visible to Android)";
            } else if (totalRam >= 3L * GIB) {
                ramClass = "4 GB-class (visible to Android)";
            } else if (totalRam >= 2L * GIB) {
                ramClass = "3 GB-class or lower (visible to Android)";
            } else {
                ramClass = "under 2 GB visible to Android";
            }

            String avfStatus = avfFeature
                    ? "Advertised by Android system feature flag"
                    : "Not advertised by Android system feature flag";
            String permissionStatus = vmPermissionGranted
                    ? "Granted to this APK"
                    : "Not granted to this APK (expected for a normal downloaded app)";
            String memoryAssessment = (lowRamDevice || totalRam < 5L * GIB)
                    ? "Memory headroom is limited for a guest OS plus a 3D app; start with one lightweight test app."
                    : "Memory is less constrained, but VM and graphics compatibility still need real testing.";

            StringBuilder out = new StringBuilder();
            out.append("DEVICE\n");
            out.append("Model: ").append(device).append('\n');
            out.append("Android: ").append(Build.VERSION.RELEASE)
                    .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
            out.append("Build fingerprint: ").append(Build.FINGERPRINT == null ? "unavailable" : Build.FINGERPRINT).append('\n');
            out.append("Locale: ").append(locale).append("\n\n");

            out.append("CPU / ABI\n");
            out.append("Supported ABIs: ").append(abiText).append('\n');
            out.append("ARM64 ABI: ").append(arm64 ? "yes" : "no").append('\n');
            out.append("Available processors: ").append(cores).append("\n\n");

            out.append("MEMORY / STORAGE\n");
            out.append("RAM class: ").append(ramClass).append('\n');
            out.append("Android-reported total RAM: ").append(formatBytes(totalRam)).append('\n');
            out.append("Currently available RAM: ").append(formatBytes(availableRam)).append('\n');
            out.append("Android low-RAM device flag: ").append(lowRamDevice ? "yes" : "no").append('\n');
            out.append("This app's maximum Java heap: ").append(formatBytes(maxHeap)).append('\n');
            out.append("Free internal data storage: ")
                    .append(freeStorage < 0 ? "unavailable" : formatBytes(freeStorage))
                    .append("\n\n");

            out.append("ANDROID CAPABILITIES\n");
            out.append("AVF system feature: ").append(avfStatus).append('\n');
            out.append("AVF VM permission: ").append(permissionStatus).append('\n');
            out.append("Managed profiles feature: ").append(managedUsers ? "yes" : "no").append('\n');
            out.append("Picture-in-Picture feature: ").append(pictureInPicture ? "yes" : "no").append('\n');
            out.append("OpenGL ES requirement: ").append(glesVersion).append("\n\n");

            out.append("INTERPRETATION\n");
            out.append("Full Android guest VM: NOT VERIFIED. An AVF feature flag does not give an ordinary APK the restricted VM permission or prove that it can launch an interactive Android guest.\n");
            out.append("Restricted permission check: ").append(permissionStatus).append(".\n");
            out.append("App-container approach: a separate experimental route; this report does not prove app compatibility or independent graphics isolation.\n");
            out.append("Memory assessment: ").append(memoryAssessment).append("\n");
            out.append("Recommended next test: one harmless, lightweight app in one isolated session. Measure app launch, input, graphics, audio, storage separation, and memory before trying multiple sessions.\n");
            out.append("Root status: not checked; this app does not probe for root.\n");

            reportBody = out.toString();

            if (avfFeature && vmPermissionGranted) {
                summaryView.setText("AVF feature and VM permission are both visible. VM launch still requires a separate controlled test.");
                summaryView.setTextColor(GREEN);
            } else if (avfFeature) {
                summaryView.setText("AVF is advertised, but this APK does not have the restricted permission needed to use its VM APIs.");
                summaryView.setTextColor(AMBER);
            } else {
                summaryView.setText("No public AVF support signal detected. A normal APK cannot assume full-VM capability.");
                summaryView.setTextColor(AMBER);
            }
            refreshReport();
        } catch (RuntimeException exception) {
            reportBody = "The diagnostic could not complete: "
                    + exception.getClass().getSimpleName() + ": " + exception.getMessage();
            summaryView.setText("Some device checks failed. Copy the report and share it for review.");
            summaryView.setTextColor(AMBER);
            refreshReport();
        }
    }

    private void refreshReport() {
        if (reportView != null) {
            reportView.setText(reportBody + "\n\n" + gpuDetails);
        }
    }

    private void copyReport() {
        String report = reportBody + "\n\n" + gpuDetails;
        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) {
            Toast.makeText(this, "Clipboard is unavailable.", Toast.LENGTH_SHORT).show();
            return;
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("RMUL device diagnostic", report));
        Toast.makeText(this, "Diagnostic report copied.", Toast.LENGTH_SHORT).show();
    }

    private static String safeGlString(GL10 gl, int name) {
        try {
            String value = gl.glGetString(name);
            return value == null ? "unavailable" : value;
        } catch (RuntimeException exception) {
            return "unavailable";
        }
    }

    private static String formatGlEsVersion(int version) {
        int major = (version >>> 16) & 0xffff;
        int minor = version & 0xffff;
        return major + "." + minor;
    }

    private static String formatBytes(long bytes) {
        if (bytes <= 0) return "unavailable";
        return String.format(Locale.US, "%.2f GB", bytes / (double) GIB);
    }

    private static String join(String[] values, String separator) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) result.append(separator);
            result.append(values[i]);
        }
        return result.toString();
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(15), dp(16), dp(15));
        GradientDrawable background = new GradientDrawable();
        background.setColor(PANEL);
        background.setCornerRadius(dp(17));
        panel.setBackground(background);
        LinearLayout.LayoutParams panelParams = params(-1, -2);
        panelParams.topMargin = dp(14);
        parent.addView(panel, panelParams);
        return panel;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        return view;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTextColor(WHITE);
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.rgb(49, 72, 112));
        background.setCornerRadius(dp(12));
        button.setBackground(background);
        return button;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (glProbe != null) glProbe.onResume();
    }

    @Override
    protected void onPause() {
        if (glProbe != null) glProbe.onPause();
        super.onPause();
    }
}
