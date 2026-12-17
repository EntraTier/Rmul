package com.entratier.rmul;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.UserHandle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.text.InputType;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.entratier.rmul.admin.ProvisioningIntents;
import com.entratier.rmul.diagnostics.DeviceCompatibilityActivity;
import com.entratier.rmul.friends.FriendReconnectManager;
import com.entratier.rmul.instance.RobloxInstance;
import com.entratier.rmul.instance.RobloxInstanceManager;
import com.entratier.rmul.instance.RobloxLauncher;
import com.entratier.rmul.profile.ProfileManager;
import com.entratier.rmul.profile.WorkProfileSetup;
import com.entratier.rmul.power.RobloxWakeLockController;

import java.util.List;

public final class MainActivity extends Activity {
    private static final int REQUEST_PROFILE_PROVISIONING = 5103;
    private static final int BACKGROUND = Color.rgb(10, 15, 29);
    private static final int PANEL = Color.rgb(22, 30, 49);
    private static final int TILE = Color.rgb(31, 42, 65);
    private static final int WHITE = Color.rgb(242, 246, 255);
    private static final int MUTED = Color.rgb(163, 178, 204);
    private static final int BLUE = Color.rgb(128, 169, 255);
    private static final int GREEN = Color.rgb(126, 220, 176);
    private static final String PLAY_STORE_PACKAGE = "com.android.vending";

    private LauncherApps launcherApps;
    private ProfileManager profileManager;
    private RobloxInstanceManager instanceManager;
    private RobloxLauncher robloxLauncher;
    private FriendReconnectManager friendReconnectManager;
    private RobloxWakeLockController wakeLockController;

    private LinearLayout instanceList;
    private TextView summary;
    private TextView profileStatus;
    private Button setupProfileButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        launcherApps = (LauncherApps) getSystemService(Context.LAUNCHER_APPS_SERVICE);
        profileManager = new ProfileManager(
                launcherApps,
                (android.os.UserManager) getSystemService(Context.USER_SERVICE));
        instanceManager = new RobloxInstanceManager(launcherApps, profileManager);
        robloxLauncher = new RobloxLauncher(launcherApps);
        friendReconnectManager = new FriendReconnectManager(this);
        wakeLockController = new RobloxWakeLockController(this);
        buildDashboard();
        refreshDashboard();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Returning to RMUL ends the launch-scoped CPU wake lock.
        if (wakeLockController != null) wakeLockController.release();
        refreshDashboard();
    }

    private void buildDashboard() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(26), dp(20), dp(28));
        scroll.addView(root);
        setContentView(scroll);

        TextView eyebrow = text("ENTRATIER  /  LOCAL ANDROID PROFILES", 10, BLUE, true);
        eyebrow.setLetterSpacing(0.12f);
        root.addView(eyebrow);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams titleParams = params(-1, -2);
        titleParams.topMargin = dp(5);
        root.addView(titleRow, titleParams);

        TextView title = text("RMUL", 34, WHITE, true);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        titleRow.addView(text("LOCAL", 11, GREEN, true));

        TextView subtitle = text("Roblox instance manager", 16, WHITE, true);
        LinearLayout.LayoutParams subtitleParams = params(-1, -2);
        subtitleParams.topMargin = dp(4);
        root.addView(subtitle, subtitleParams);

        TextView description = text(
                "Each instance is a Roblox installation inside an Android profile. Android manages profile isolation and app processes; RMUL discovers and launches the installations Android exposes.",
                13, MUTED, false);
        LinearLayout.LayoutParams descriptionParams = params(-1, -2);
        descriptionParams.topMargin = dp(8);
        root.addView(description, descriptionParams);

        LinearLayout instancesCard = card(root);
        TextView instancesHeading = text("YOUR ROBLOX INSTANCES", 11, BLUE, true);
        instancesHeading.setLetterSpacing(0.08f);
        instancesCard.addView(instancesHeading);

        summary = text("Checking accessible profiles…", 12, MUTED, false);
        LinearLayout.LayoutParams summaryParams = params(-1, -2);
        summaryParams.topMargin = dp(8);
        instancesCard.addView(summary, summaryParams);

        instanceList = new LinearLayout(this);
        instanceList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams listParams = params(-1, -2);
        listParams.topMargin = dp(6);
        instancesCard.addView(instanceList, listParams);

        Button refresh = button("Refresh instances");
        LinearLayout.LayoutParams refreshParams = params(-1, dp(46));
        refreshParams.topMargin = dp(12);
        instancesCard.addView(refresh, refreshParams);
        refresh.setOnClickListener(v -> refreshDashboard());

        addAutoWakeLockCard(root);
        addFriendReconnectCard(root);

        LinearLayout addCard = card(root);
        TextView addHeading = text("ADD AN INSTANCE", 11, BLUE, true);
        addHeading.setLetterSpacing(0.08f);
        addCard.addView(addHeading);

        profileStatus = text("Checking Android profile setup…", 12, MUTED, false);
        LinearLayout.LayoutParams profileStatusParams = params(-1, -2);
        profileStatusParams.topMargin = dp(8);
        addCard.addView(profileStatus, profileStatusParams);

        setupProfileButton = button("Set up Work profile");
        LinearLayout.LayoutParams setupParams = params(-1, dp(48));
        setupParams.topMargin = dp(10);
        addCard.addView(setupProfileButton, setupParams);
        setupProfileButton.setOnClickListener(v -> beginProfileProvisioning());

        LinearLayout compatibilityCard = card(root);
        TextView compatibilityHeading = text("DEVICE COMPATIBILITY", 11, BLUE, true);
        compatibilityHeading.setLetterSpacing(0.08f);
        compatibilityCard.addView(compatibilityHeading);

        TextView compatibilityDescription = text(
                "Review the profiles and Roblox installations currently visible to this RMUL copy, plus device memory information.",
                12, MUTED, false);
        LinearLayout.LayoutParams compatibilityDescriptionParams = params(-1, -2);
        compatibilityDescriptionParams.topMargin = dp(8);
        compatibilityCard.addView(compatibilityDescription, compatibilityDescriptionParams);

        Button compatibility = button("Open compatibility report");
        LinearLayout.LayoutParams compatibilityParams = params(-1, dp(46));
        compatibilityParams.topMargin = dp(10);
        compatibilityCard.addView(compatibility, compatibilityParams);
        compatibility.setOnClickListener(v ->
                startActivity(new Intent(this, DeviceCompatibilityActivity.class)));

        TextView footer = text(
                "Installed, launchable, and simultaneously running are different states. RMUL does not create virtual Android devices or guarantee that Android keeps Roblox running in the background.",
                11, MUTED, false);
        LinearLayout.LayoutParams footerParams = params(-1, -2);
        footerParams.topMargin = dp(20);
        root.addView(footer, footerParams);
    }

    private void refreshDashboard() {
        if (instanceList == null || summary == null) return;
        RobloxInstanceManager.DiscoveryResult result = instanceManager.discover();
        List<RobloxInstance> instances = result.getInstances();
        int profileCount = instances.size();
        int installedCount = result.getInstalledCount();

        summary.setText("Profiles exposed: " + profileCount
                + "  •  Roblox installations: " + installedCount);
        instanceList.removeAllViews();

        if (instances.isEmpty()) {
            instanceList.addView(text(
                    "No Android profiles could currently be inspected. Open Roblox from the profile's own app drawer if Android restricts cross-profile discovery.",
                    12, MUTED, false));
        } else {
            for (RobloxInstance instance : instances) addInstanceCard(instance);
        }

        WorkProfileSetup.Status setup = WorkProfileSetup.inspect(this, launcherApps);
        profileStatus.setText(setup.getMessage());
        setupProfileButton.setVisibility(setup.isAvailable() ? View.VISIBLE : View.GONE);
    }

    private void addInstanceCard(RobloxInstance instance) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(12), dp(12), dp(12));
        panel.setBackground(roundRect(TILE, 14));
        LinearLayout.LayoutParams panelParams = params(-1, -2);
        panelParams.topMargin = dp(9);
        instanceList.addView(panel, panelParams);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(header);

        Drawable appIcon = findRobloxIcon(instance);
        if (appIcon != null) {
            ImageView icon = new ImageView(this);
            icon.setImageDrawable(appIcon);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(42), dp(42));
            iconParams.rightMargin = dp(10);
            header.addView(icon, iconParams);
        }

        LinearLayout titleStack = new LinearLayout(this);
        titleStack.setOrientation(LinearLayout.VERTICAL);
        titleStack.addView(text(instance.getDisplayName(), 15, WHITE, true));
        titleStack.addView(text(instance.getProfileLabel(), 11, MUTED, false));
        header.addView(titleStack, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView packageName = text(RobloxInstanceManager.ROBLOX_PACKAGE_NAME, 10, MUTED, false);
        LinearLayout.LayoutParams packageParams = params(-1, -2);
        packageParams.topMargin = dp(7);
        panel.addView(packageName, packageParams);

        TextView status = text(statusText(instance), 12,
                instance.isInstalled() ? GREEN : MUTED, false);
        LinearLayout.LayoutParams statusParams = params(-1, -2);
        statusParams.topMargin = dp(5);
        panel.addView(status, statusParams);

        if (instance.isLaunchable()) {
            Button open = button("Open Roblox");
            LinearLayout.LayoutParams openParams = params(-1, dp(44));
            openParams.topMargin = dp(10);
            panel.addView(open, openParams);
            open.setOnClickListener(v -> {
                RobloxLauncher.LaunchResult launch = robloxLauncher.launch(instance);
                String message = launch.getMessage();
                if (launch.isSuccess() && wakeLockController.isEnabled()) {
                    boolean held = wakeLockController.acquireForRobloxLaunch();
                    message += held
                            ? " CPU wake lock active for up to 60 minutes."
                            : " RMUL could not acquire the CPU wake lock on this device.";
                }
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            });
        } else if (instance.getStatus() == RobloxInstance.Status.NOT_INSTALLED) {
            Button install = button("Open app store in this profile");
            LinearLayout.LayoutParams installParams = params(-1, dp(44));
            installParams.topMargin = dp(10);
            panel.addView(install, installParams);
            install.setOnClickListener(v -> openStoreForProfile(instance.getUserHandle()));
        }
    }



    /**
     * Opt-in, profile-local CPU wake lock. It is acquired only after a Roblox
     * launch request is accepted and is released when RMUL resumes or the user
     * disables the feature. A one-hour timeout is enforced by the controller.
     */
    private void addAutoWakeLockCard(LinearLayout root) {
        LinearLayout wakeCard = card(root);
        TextView heading = text("AUTO WAKE LOCK", 11, BLUE, true);
        heading.setLetterSpacing(0.08f);
        wakeCard.addView(heading);

        TextView description = text(
                "Optionally keep the CPU awake after you open Roblox, including when the display turns off. RMUL releases the lock when you return to this dashboard. A 60-minute timeout is the safety limit.",
                12, MUTED, false);
        LinearLayout.LayoutParams descriptionParams = params(-1, -2);
        descriptionParams.topMargin = dp(8);
        wakeCard.addView(description, descriptionParams);

        CheckBox toggle = new CheckBox(this);
        toggle.setText("Enable Auto Wake Lock");
        toggle.setTextColor(WHITE);
        toggle.setTextSize(14);
        toggle.setButtonTintList(
                android.content.res.ColorStateList.valueOf(Color.rgb(128, 169, 255)));
        toggle.setChecked(wakeLockController.isEnabled());
        LinearLayout.LayoutParams toggleParams = params(-1, -2);
        toggleParams.topMargin = dp(7);
        wakeCard.addView(toggle, toggleParams);

        TextView status = text(
                wakeLockController.isEnabled()
                        ? "Enabled • activates after the next successful Roblox launch."
                        : "Disabled • Roblox launches normally without a wake lock.",
                11, MUTED, false);
        LinearLayout.LayoutParams statusParams = params(-1, -2);
        statusParams.topMargin = dp(2);
        wakeCard.addView(status, statusParams);

        toggle.setOnCheckedChangeListener((buttonView, checked) -> {
            wakeLockController.setEnabled(checked);
            status.setText(checked
                    ? "Enabled • activates after the next successful Roblox launch."
                    : "Disabled • any active RMUL wake lock has been released.");
        });

        TextView warning = text(
                "Battery note: a partial wake lock prevents CPU sleep and can use more battery. It does not keep the screen on, prevent Android from pausing Roblox, or guarantee background gameplay. Turn it off when you do not need it.",
                11, MUTED, false);
        LinearLayout.LayoutParams warningParams = params(-1, -2);
        warningParams.topMargin = dp(8);
        wakeCard.addView(warning, warningParams);
    }

    @Override
    protected void onDestroy() {
        if (wakeLockController != null) wakeLockController.release();
        super.onDestroy();
    }

    /**
     * Friend links are opened by the Android profile that hosts this RMUL copy.
     * A separate RMUL installation in another profile has its own private saved target.
     */
    private void addFriendReconnectCard(LinearLayout root) {
        LinearLayout friendCard = card(root);
        TextView heading = text("FRIEND RECONNECT", 11, BLUE, true);
        heading.setLetterSpacing(0.08f);
        friendCard.addView(heading);

        TextView description = text(
                "Save a friend's numeric Roblox user ID or official profile URL. Reconnect opens that profile in this Android profile so Roblox can offer Join Experience when available.",
                12, MUTED, false);
        LinearLayout.LayoutParams descriptionParams = params(-1, -2);
        descriptionParams.topMargin = dp(8);
        friendCard.addView(description, descriptionParams);

        EditText friendInput = new EditText(this);
        friendInput.setSingleLine(true);
        friendInput.setTextSize(14);
        friendInput.setTextColor(WHITE);
        friendInput.setHintTextColor(MUTED);
        friendInput.setHint("Roblox user ID or profile URL");
        friendInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        friendInput.setPadding(dp(10), dp(10), dp(10), dp(10));
        friendInput.setBackground(roundRect(TILE, 10));
        String savedFriendId = friendReconnectManager.getSavedFriendUserId();
        if (savedFriendId != null) friendInput.setText(savedFriendId);
        LinearLayout.LayoutParams inputParams = params(-1, dp(52));
        inputParams.topMargin = dp(10);
        friendCard.addView(friendInput, inputParams);

        TextView savedStatus = text(
                savedFriendId == null
                        ? "No friend saved in this Android profile."
                        : "Saved friend user ID: " + savedFriendId,
                11, MUTED, false);
        LinearLayout.LayoutParams statusParams = params(-1, -2);
        statusParams.topMargin = dp(7);
        friendCard.addView(savedStatus, statusParams);

        Button reconnect = button("Reconnect / open friend profile");

        Button saveFriend = button("Save friend");
        LinearLayout.LayoutParams saveParams = params(-1, dp(42));
        saveParams.topMargin = dp(9);
        friendCard.addView(saveFriend, saveParams);
        saveFriend.setOnClickListener(v -> {
            try {
                String normalized = friendReconnectManager.saveFriendUserId(
                        friendInput.getText().toString());
                friendInput.setText(normalized);
                savedStatus.setText("Saved friend user ID: " + normalized);
                reconnect.setEnabled(true);
                Toast.makeText(this, "Friend saved locally for this Android profile.",
                        Toast.LENGTH_LONG).show();
            } catch (IllegalArgumentException exception) {
                Toast.makeText(this, exception.getMessage(), Toast.LENGTH_LONG).show();
            }
        });

        LinearLayout.LayoutParams reconnectParams = params(-1, dp(44));
        reconnectParams.topMargin = dp(7);
        friendCard.addView(reconnect, reconnectParams);
        reconnect.setEnabled(savedFriendId != null);
        reconnect.setOnClickListener(v -> openSavedFriendProfile());

        Button clearFriend = button("Clear saved friend");
        LinearLayout.LayoutParams clearParams = params(-1, dp(40));
        clearParams.topMargin = dp(5);
        friendCard.addView(clearFriend, clearParams);
        clearFriend.setOnClickListener(v -> {
            friendReconnectManager.clearSavedFriend();
            friendInput.setText("");
            savedStatus.setText("No friend saved in this Android profile.");
            reconnect.setEnabled(false);
            Toast.makeText(this, "Saved friend cleared.", Toast.LENGTH_SHORT).show();
        });

        TextView note = text(
                "Profile-specific: this saved friend belongs only to the Android profile running this RMUL copy. Open RMUL inside another profile to save a different friend for that account. Roblox controls whether Join Experience is available; RMUL cannot force access, confirm a completed join, or detect a disconnect automatically.",
                11, MUTED, false);
        LinearLayout.LayoutParams noteParams = params(-1, -2);
        noteParams.topMargin = dp(9);
        friendCard.addView(note, noteParams);
    }

    private void openSavedFriendProfile() {
        String userId = friendReconnectManager.getSavedFriendUserId();
        if (userId == null || userId.isEmpty()) {
            Toast.makeText(this, "Save a friend first.", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            Intent profileIntent = new Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(FriendReconnectManager.profileUrl(userId)));
            startActivity(profileIntent);
            Toast.makeText(this,
                    "Friend profile opened. Use Roblox's Join Experience option when it is available.",
                    Toast.LENGTH_LONG).show();
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this,
                    "No app is available to open the Roblox profile link.",
                    Toast.LENGTH_LONG).show();
        } catch (RuntimeException exception) {
            Toast.makeText(this,
                    "Android could not open the friend profile link.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private Drawable findRobloxIcon(RobloxInstance instance) {
        if (launcherApps == null || instance.getUserHandle() == null) return null;
        try {
            List<LauncherActivityInfo> activities = launcherApps.getActivityList(
                    RobloxInstanceManager.ROBLOX_PACKAGE_NAME, instance.getUserHandle());
            if (activities == null || activities.isEmpty()) return null;
            return activities.get(0).getBadgedIcon(0);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private String statusText(RobloxInstance instance) {
        switch (instance.getStatus()) {
            case INSTALLED:
                return "Installed • ready for a launch request";
            case NOT_INSTALLED:
                return "Not detected in this profile. Install it from this profile's app store.";
            case ACCESS_BLOCKED:
                return "Android restricted inspection of this profile.";
            case PROFILE_UNAVAILABLE:
            default:
                return "This profile is unavailable or its package list could not be read.";
        }
    }

    private void openStoreForProfile(UserHandle user) {
        if (launcherApps == null || user == null) return;
        try {
            List<UserHandle> profiles = launcherApps.getProfiles();
            if (profiles == null || !profiles.contains(user)) {
                Toast.makeText(this,
                        "Android no longer exposes this profile. Refresh RMUL.",
                        Toast.LENGTH_LONG).show();
                return;
            }

            List<LauncherActivityInfo> stores =
                    launcherApps.getActivityList(PLAY_STORE_PACKAGE, user);
            if (stores == null || stores.isEmpty()) {
                Toast.makeText(this,
                        "The app store is not visible in this profile. Open this profile's app drawer and install Roblox there.",
                        Toast.LENGTH_LONG).show();
                return;
            }

            launcherApps.startMainActivity(
                    stores.get(0).getComponentName(), user, new Rect(), new Bundle());
        } catch (SecurityException exception) {
            Toast.makeText(this,
                    "Android denied opening the app store in that profile. Use its own app drawer.",
                    Toast.LENGTH_LONG).show();
        } catch (RuntimeException exception) {
            Toast.makeText(this,
                    "Could not open the app store in that profile.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void beginProfileProvisioning() {
        WorkProfileSetup.Status status = WorkProfileSetup.inspect(this, launcherApps);
        profileStatus.setText(status.getMessage());
        if (!status.isAvailable()) {
            setupProfileButton.setVisibility(View.GONE);
            return;
        }

        Intent provisioningIntent = ProvisioningIntents.createManagedProfileIntent(this);
        try {
            startActivityForResult(provisioningIntent, REQUEST_PROFILE_PROVISIONING);
            profileStatus.setText(
                    "Android's Work profile setup is open. Continue only through the system setup screens.");
        } catch (SecurityException exception) {
            setupProfileButton.setVisibility(View.GONE);
            profileStatus.setText(
                    "Android denied managed-profile setup. Use the device's built-in Work profile or Dual Apps feature, if available.");
        } catch (RuntimeException exception) {
            setupProfileButton.setVisibility(View.GONE);
            profileStatus.setText(
                    "Android could not start managed-profile setup on this device.");
        }
    }

    @Override
    @Deprecated
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_PROFILE_PROVISIONING) return;

        if (resultCode == RESULT_OK) {
            Toast.makeText(this,
                    "Android accepted the provisioning step. Finish setup in Android, then refresh RMUL.",
                    Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this,
                    "Work-profile setup was canceled or not permitted by Android.",
                    Toast.LENGTH_LONG).show();
        }
        refreshDashboard();
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(15), dp(15), dp(15), dp(15));
        panel.setBackground(roundRect(PANEL, 18));
        LinearLayout.LayoutParams panelParams = params(-1, -2);
        panelParams.topMargin = dp(16);
        parent.addView(panel, panelParams);
        return panel;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTextColor(WHITE);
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
