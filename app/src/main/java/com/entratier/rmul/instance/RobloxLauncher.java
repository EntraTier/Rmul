package com.entratier.rmul.instance;

import android.content.ComponentName;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.UserHandle;

import java.util.List;

/** Requests an Android-managed launch in the selected, currently accessible profile. */
public final class RobloxLauncher {
    private final LauncherApps launcherApps;

    public RobloxLauncher(LauncherApps launcherApps) {
        this.launcherApps = launcherApps;
    }

    public LaunchResult launch(RobloxInstance instance) {
        if (launcherApps == null) {
            return new LaunchResult(false, "Android's app-launch service is unavailable.");
        }
        if (instance == null || instance.getUserHandle() == null) {
            return new LaunchResult(false, "The selected profile reference is no longer valid. Refresh instances.");
        }

        UserHandle targetUser = instance.getUserHandle();
        try {
            List<UserHandle> accessibleProfiles = launcherApps.getProfiles();
            if (accessibleProfiles == null || !accessibleProfiles.contains(targetUser)) {
                return new LaunchResult(false,
                        "Android no longer exposes this profile to RMUL. Refresh the instance list.");
            }

            List<LauncherActivityInfo> activities =
                    launcherApps.getActivityList(RobloxInstanceManager.ROBLOX_PACKAGE_NAME, targetUser);
            if (activities == null || activities.isEmpty()) {
                return new LaunchResult(false,
                        "Roblox is no longer installed or launchable in this profile.");
            }

            ComponentName component = activities.get(0).getComponentName();
            launcherApps.startMainActivity(component, targetUser, new Rect(), new Bundle());
            return new LaunchResult(true,
                    "Android accepted the Roblox launch request for " + instance.getProfileLabel() + ".");
        } catch (SecurityException exception) {
            return new LaunchResult(false,
                    "Android denied the launch request. Open Roblox from that profile's app drawer.");
        } catch (RuntimeException exception) {
            return new LaunchResult(false,
                    "Android could not launch Roblox in this profile: "
                            + exception.getClass().getSimpleName() + ".");
        }
    }

    public static final class LaunchResult {
        private final boolean success;
        private final String message;

        LaunchResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }
    }
}
