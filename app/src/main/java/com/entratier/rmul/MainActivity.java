package com.entratier.rmul;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Process;
import android.os.UserHandle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.entratier.rmul.admin.RmulAdminReceiver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int REQUEST_PROFILE_PROVISIONING = 4101;
    private static final int REQUEST_PROFILE_APP_MARKET = 4102;

    private static final int COLOR_BACKGROUND = Color.rgb(11, 16, 32);
    private static final int COLOR_SURFACE = Color.rgb(23, 31, 52);
    private static final int COLOR_SURFACE_ALT = Color.rgb(31, 42, 67);
    private static final int COLOR_TEXT = Color.rgb(241, 245, 255);
    private static final int COLOR_MUTED = Color.rgb(164, 178, 205);
    private static final int COLOR_ACCENT = Color.rgb(130, 169, 255);

    private LauncherApps launcherApps;
    private DevicePolicyManager devicePolicyManager;
    private LinearLayout content;
    private LinearLayout profileContainer;
    private TextView statusText;
    private Button setupButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        launcherApps = (LauncherApps) getSystemService(LAUNCHER_APPS_SERVICE);
        devicePolicyManager = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);

        buildScreen();
        refreshProfilesAndApps();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (content != null) {
            refreshProfilesAndApps();
        }
    }

    private void buildScreen() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(COLOR_BACKGROUND);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(22), dp(28), dp(22), dp(28));
        scrollView.addView(content);
        setContentView(scrollView);

        TextView eyebrow = text("ANDROID PROFILE MANAGER", 11, COLOR_ACCENT, true);
        eyebrow.setLetterSpacing(0.12f);
        content.addView(eyebrow);

        TextView title = text("RMUL", 34, COLOR_TEXT, true);
        LinearLayout.LayoutParams titleParams = params(-2, -2);
        titleParams.topMargin = dp(5);
        content.addView(title, titleParams);

        TextView subtitle = text(
                "Keep app installations separated by Android profile.",
                15, COLOR_MUTED, false);
        LinearLayout.LayoutParams subtitleParams = params(-1, -2);
        subtitleParams.topMargin = dp(4);
        content.addView(subtitle, subtitleParams);

        LinearLayout statusCard = card();
        TextView statusTitle = text("DEVICE STATUS", 11, COLOR_ACCENT, true);
        statusTitle.setLetterSpacing(0.08f);
        statusCard.addView(statusTitle);

        statusText = text("Checking profile support…", 14, COLOR_TEXT, false);
        LinearLayout.LayoutParams statusParams = params(-1, -2);
        statusParams.topMargin = dp(10);
        statusCard.addView(statusText, statusParams);

        setupButton = button("Set up secondary profile");
        setupButton.setOnClickListener(v -> beginProfileProvisioning());
        LinearLayout.LayoutParams setupParams = params(-1, dp(52));
        setupParams.topMargin = dp(16);
        statusCard.addView(setupButton, setupParams);

        TextView setupNote = text(
                "Android will show its own setup and consent screens. RMUL cannot override device restrictions.",
                12, COLOR_MUTED, false);
        LinearLayout.LayoutParams noteParams = params(-1, -2);
        noteParams.topMargin = dp(10);
        statusCard.addView(setupNote, noteParams);

        TextView appsHeader = text("AVAILABLE PROFILES", 12, COLOR_ACCENT, true);
        appsHeader.setLetterSpacing(0.1f);
        LinearLayout.LayoutParams headerParams = params(-1, -2);
        headerParams.topMargin = dp(26);
        content.addView(appsHeader, headerParams);

        profileContainer = new LinearLayout(this);
        profileContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams profilesParams = params(-1, -2);
        profilesParams.topMargin = dp(10);
        content.addView(profileContainer, profilesParams);

        TextView footer = text(
                "Separate profiles mean separate app data. App compatibility and background activity remain controlled by Android and each app's developer.",
                12, COLOR_MUTED, false);
        LinearLayout.LayoutParams footerParams = params(-1, -2);
        footerParams.topMargin = dp(22);
        content.addView(footer, footerParams);
    }

    private void refreshProfilesAndApps() {
        if (launcherApps == null || profileContainer == null) {
            return;
        }

        profileContainer.removeAllViews();

        boolean supportsManagedUsers = getPackageManager()
                .hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS);
        boolean thisIsProfileOwner = devicePolicyManager != null
                && devicePolicyManager.isProfileOwnerApp(getPackageName());

        List<UserHandle> profiles;
        try {
            profiles = launcherApps.getProfiles();
        } catch (RuntimeException exception) {
            profiles = Collections.singletonList(Process.myUserHandle());
        }

        if (profiles == null || profiles.isEmpty()) {
            profiles = Collections.singletonList(Process.myUserHandle());
        }

        boolean hasSecondaryProfile = profiles.size() > 1;
        StringBuilder status = new StringBuilder();

        status.append(supportsManagedUsers
                ? "This device reports managed-profile support."
                : "This device does not report managed-profile support.");

        status.append("\nAccessible profiles: ").append(profiles.size()).append(".");
        if (thisIsProfileOwner) {
            status.append("\nRMUL is the profile-owner app in this profile.");
        }
        if (hasSecondaryProfile) {
            status.append("\nA secondary profile is visible to RMUL.");
        } else {
            status.append("\nNo additional profile is currently visible.");
        }
        statusText.setText(status.toString());

        boolean canProvision = supportsManagedUsers
                && !hasSecondaryProfile
                && !thisIsProfileOwner
                && devicePolicyManager != null
                && devicePolicyManager.isProvisioningAllowed(
                        DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE);

        setupButton.setVisibility(canProvision ? View.VISIBLE : View.GONE);

        UserHandle currentUser = Process.myUserHandle();
        int secondaryIndex = 0;

        for (UserHandle profile : profiles) {
            boolean isCurrentProfile = currentUser.equals(profile);
            String profileTitle;

            if (isCurrentProfile) {
                profileTitle = "This Android profile";
            } else {
                secondaryIndex++;
                profileTitle = "Secondary profile " + secondaryIndex;
            }

            addProfileCard(profile, profileTitle, isCurrentProfile);
        }

        if (!hasSecondaryProfile && supportsManagedUsers && !thisIsProfileOwner) {
            TextView hint = text(
                    "After Android finishes profile setup, return here and refresh. Install apps separately in the secondary profile to keep their data independent.",
                    12, COLOR_MUTED, false);
            LinearLayout.LayoutParams hintParams = params(-1, -2);
            hintParams.topMargin = dp(12);
            profileContainer.addView(hint, hintParams);
        }
    }

    private void addProfileCard(UserHandle profile, String profileTitle, boolean isCurrentProfile) {
        LinearLayout panel = makeCard();
        LinearLayout.LayoutParams panelParams = params(-1, -2);
        panelParams.topMargin = dp(12);
        profileContainer.addView(panel, panelParams);

        LinearLayout heading = new LinearLayout(this);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        heading.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = text(profileTitle, 17, COLOR_TEXT, true);
        heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView profileTag = text(isCurrentProfile ? "CURRENT" : "ISOLATED", 10, COLOR_ACCENT, true);
        heading.addView(profileTag);
        panel.addView(heading);

        if (!isCurrentProfile && android.os.Build.VERSION.SDK_INT >= 28) {
            Button marketButton = button("Open this profile's app store");
            LinearLayout.LayoutParams marketParams = params(-1, dp(46));
            marketParams.topMargin = dp(12);
            panel.addView(marketButton, marketParams);
            marketButton.setOnClickListener(v -> openProfileAppMarket(profile));
        }

        List<LauncherActivityInfo> activities;
        try {
            activities = new ArrayList<>(launcherApps.getActivityList(null, profile));
        } catch (RuntimeException exception) {
            TextView unavailable = text(
                    "Android is not exposing this profile's app list right now.",
                    13, COLOR_MUTED, false);
            LinearLayout.LayoutParams unavailableParams = params(-1, -2);
            unavailableParams.topMargin = dp(10);
            panel.addView(unavailable, unavailableParams);
            return;
        }

        activities.removeIf(info -> getPackageName().equals(
                info.getApplicationInfo().packageName));

        activities.sort(Comparator.comparing(
                info -> info.getLabel().toString().toLowerCase(Locale.ROOT)));

        TextView count = text(
                activities.size() + " launchable app(s)",
                12, COLOR_MUTED, false);
        LinearLayout.LayoutParams countParams = params(-1, -2);
        countParams.topMargin = dp(8);
        panel.addView(count, countParams);

        if (activities.isEmpty()) {
            TextView empty = text(
                    "No launchable apps were returned for this profile.",
                    13, COLOR_MUTED, false);
            LinearLayout.LayoutParams emptyParams = params(-1, -2);
            emptyParams.topMargin = dp(10);
            panel.addView(empty, emptyParams);
            return;
        }

        for (LauncherActivityInfo activityInfo : activities) {
            panel.addView(appRow(activityInfo, profile));
        }
    }

    private View appRow(LauncherActivityInfo info, UserHandle profile) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(10), dp(8), dp(10));

        GradientDrawable background = new GradientDrawable();
        background.setColor(COLOR_SURFACE_ALT);
        background.setCornerRadius(dp(12));
        row.setBackground(background);

        LinearLayout.LayoutParams rowParams = params(-1, -2);
        rowParams.topMargin = dp(8);
        row.setLayoutParams(rowParams);

        ImageView icon = new ImageView(this);
        Drawable drawable = info.getBadgedIcon(0);
        if (drawable != null) {
            icon.setImageDrawable(drawable);
        }
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(42), dp(42));
        iconParams.rightMargin = dp(12);
        row.addView(icon, iconParams);

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.addView(text(info.getLabel().toString(), 14, COLOR_TEXT, true));
        labels.addView(text(
                info.getApplicationInfo().packageName,
                10, COLOR_MUTED, false));
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView launch = text("OPEN", 11, COLOR_ACCENT, true);
        row.addView(launch);

        row.setOnClickListener(v -> launchApp(info, profile));
        return row;
    }

    private void launchApp(LauncherActivityInfo info, UserHandle profile) {
        try {
            launcherApps.startMainActivity(
                    info.getComponentName(),
                    profile,
                    new Rect(),
                    new Bundle());
        } catch (SecurityException | IllegalStateException exception) {
            Toast.makeText(
                    this,
                    "Android did not allow RMUL to launch this profile's app. Open it from the profile's own app drawer.",
                    Toast.LENGTH_LONG
            ).show();
        } catch (RuntimeException exception) {
            Toast.makeText(this, "The app could not be launched.", Toast.LENGTH_SHORT).show();
        }
    }

    private void openProfileAppMarket(UserHandle profile) {
        if (android.os.Build.VERSION.SDK_INT < 28) {
            Toast.makeText(this, "Profile app-store shortcut needs Android 9 or newer.", Toast.LENGTH_LONG).show();
            return;
        }

        try {
            IntentSender sender = launcherApps.getAppMarketActivityIntent(null, profile);
            if (sender == null) {
                Toast.makeText(
                        this,
                        "No app store is available in this profile. Use the profile's system app drawer or setup.",
                        Toast.LENGTH_LONG
                ).show();
                return;
            }

            startIntentSenderForResult(
                    sender,
                    REQUEST_PROFILE_APP_MARKET,
                    new Intent(),
                    0,
                    0,
                    0
            );
        } catch (IntentSender.SendIntentException | SecurityException exception) {
            Toast.makeText(
                    this,
                    "Android could not open an app store in this profile.",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void beginProfileProvisioning() {
        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)) {
            Toast.makeText(
                    this,
                    "This device does not report managed-profile support.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        if (devicePolicyManager == null
                || !devicePolicyManager.isProvisioningAllowed(
                        DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)) {
            Toast.makeText(
                    this,
                    "Android currently does not allow managed-profile provisioning on this device.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        ComponentName adminComponent = new ComponentName(this, RmulAdminReceiver.class);
        Intent provisioningIntent = new Intent(
                DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE);
        provisioningIntent.putExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
                adminComponent.flattenToString());

        if (provisioningIntent.resolveActivity(getPackageManager()) == null) {
            Toast.makeText(
                    this,
                    "No Android managed-profile setup activity is available.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        try {
            startActivityForResult(provisioningIntent, REQUEST_PROFILE_PROVISIONING);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(
                    this,
                    "Android could not start managed-profile setup.",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    @Override
    @Deprecated
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_PROFILE_PROVISIONING) {
            refreshProfilesAndApps();
            if (resultCode == RESULT_OK) {
                Toast.makeText(this, "Android reported that profile setup completed.", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Profile setup was cancelled or could not be completed.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private LinearLayout card() {
        LinearLayout panel = makeCard();
        LinearLayout.LayoutParams panelParams = params(-1, -2);
        panelParams.topMargin = dp(16);
        content.addView(panel, panelParams);
        return panel;
    }

    private LinearLayout makeCard() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(16), dp(16), dp(16));

        GradientDrawable background = new GradientDrawable();
        background.setColor(COLOR_SURFACE);
        background.setCornerRadius(dp(18));
        panel.setBackground(background);
        return panel;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTextColor(Color.WHITE);
        button.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(Color.rgb(64, 105, 184)));
        return button;
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        if (bold) {
            view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        }
        return view;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
