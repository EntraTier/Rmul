package com.entratier.rmul.profile;

import android.app.admin.DevicePolicyManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.UserManager;

import com.entratier.rmul.admin.ProvisioningIntents;

/** Read-only checks for the supported Android managed-work-profile setup flow. */
public final class WorkProfileSetup {
    private WorkProfileSetup() {
    }

    public static Status inspect(Context context, LauncherApps launcherApps) {
        UserManager userManager =
                (UserManager) context.getSystemService(Context.USER_SERVICE);
        boolean currentIsManaged = Build.VERSION.SDK_INT >= 30
                && userManager != null && userManager.isManagedProfile();

        if (currentIsManaged) {
            return new Status(false,
                    "This RMUL copy is already inside a managed profile. Android exposes only this profile to it; use the personal-profile RMUL to manage associated profiles.");
        }

        DevicePolicyManager dpm =
                (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (dpm == null) {
            return new Status(false,
                    "Android's device-policy service is unavailable. Use the phone's built-in Work Profile or Dual Apps feature, if provided.");
        }

        if (dpm.isDeviceOwnerApp(context.getPackageName())) {
            return new Status(false,
                    "This RMUL copy is already device owner. It cannot start another work-profile enrollment from this screen.");
        }

        if (!context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)) {
            return new Status(false,
                    "This device does not advertise Android managed-user support. Check the manufacturer's built-in Work Profile or Dual Apps feature.");
        }

        if (launcherApps != null) {
            try {
                if (launcherApps.getProfiles().size() > 1) {
                    return new Status(false,
                            "An associated profile is already visible. Install Roblox in that profile, then refresh RMUL.");
                }
            } catch (RuntimeException ignored) {
                // Continue with the provisioning availability checks below.
            }
        }

        if (userManager != null
                && userManager.hasUserRestriction(UserManager.DISALLOW_ADD_MANAGED_PROFILE)) {
            return new Status(false,
                    "Android reports that adding a managed profile is restricted by device policy.");
        }

        Intent provisioningIntent = ProvisioningIntents.createManagedProfileIntent(context);
        if (provisioningIntent.resolveActivity(context.getPackageManager()) == null) {
            return new Status(false,
                    "No Android managed-profile setup activity is available. Use the phone's built-in Work Profile or Dual Apps feature, if provided.");
        }

        if (Build.VERSION.SDK_INT >= 28
                && !dpm.isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)) {
            return new Status(false,
                    "Android reports that managed-profile provisioning is not currently allowed on this device.");
        }

        return new Status(true,
                "Android exposes a managed-profile setup flow. The system setup screens will make the final decision; RMUL cannot override device restrictions.");
    }

    public static final class Status {
        private final boolean available;
        private final String message;

        Status(boolean available, String message) {
            this.available = available;
            this.message = message;
        }

        public boolean isAvailable() {
            return available;
        }

        public String getMessage() {
            return message;
        }
    }
}
