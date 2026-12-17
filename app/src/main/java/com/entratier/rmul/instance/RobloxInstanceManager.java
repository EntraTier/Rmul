package com.entratier.rmul.instance;

import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.os.UserHandle;

import com.entratier.rmul.profile.ProfileManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Discovers the Roblox package in the profiles Android exposes to this app. */
public final class RobloxInstanceManager {
    public static final String ROBLOX_PACKAGE_NAME = "com.roblox.client";

    private final LauncherApps launcherApps;
    private final ProfileManager profileManager;

    public RobloxInstanceManager(LauncherApps launcherApps, ProfileManager profileManager) {
        this.launcherApps = launcherApps;
        this.profileManager = profileManager;
    }

    public DiscoveryResult discover() {
        ProfileManager.Discovery profileDiscovery = profileManager.discover();
        List<RobloxInstance> instances = new ArrayList<>();

        for (ProfileManager.Profile profile : profileDiscovery.getProfiles()) {
            UserHandle user = profile.getUserHandle();
            try {
                List<LauncherActivityInfo> activities =
                        launcherApps.getActivityList(ROBLOX_PACKAGE_NAME, user);
                if (activities == null || activities.isEmpty()) {
                    instances.add(new RobloxInstance(
                            profile.getDisplayName(),
                            profile.getLabel(),
                            user,
                            profile.isCurrent(),
                            RobloxInstance.Status.NOT_INSTALLED,
                            null,
                            "Roblox is not installed or has no launch activity visible in this profile."));
                } else {
                    instances.add(new RobloxInstance(
                            profile.getDisplayName(),
                            profile.getLabel(),
                            user,
                            profile.isCurrent(),
                            RobloxInstance.Status.INSTALLED,
                            activities.get(0).getComponentName(),
                            "Roblox is installed in this profile."));
                }
            } catch (SecurityException exception) {
                instances.add(new RobloxInstance(
                        profile.getDisplayName(),
                        profile.getLabel(),
                        user,
                        profile.isCurrent(),
                        RobloxInstance.Status.ACCESS_BLOCKED,
                        null,
                        "Android does not allow this RMUL copy to inspect Roblox in this profile."));
            } catch (RuntimeException exception) {
                instances.add(new RobloxInstance(
                        profile.getDisplayName(),
                        profile.getLabel(),
                        user,
                        profile.isCurrent(),
                        RobloxInstance.Status.PROFILE_UNAVAILABLE,
                        null,
                        "This profile is unavailable or Android blocked its app query."));
            }
        }

        return new DiscoveryResult(instances, profileDiscovery.getMessage());
    }

    public static final class DiscoveryResult {
        private final List<RobloxInstance> instances;
        private final String profileMessage;

        DiscoveryResult(List<RobloxInstance> instances, String profileMessage) {
            this.instances = Collections.unmodifiableList(new ArrayList<>(instances));
            this.profileMessage = profileMessage;
        }

        public List<RobloxInstance> getInstances() {
            return instances;
        }

        public String getProfileMessage() {
            return profileMessage;
        }

        public int getInstalledCount() {
            int count = 0;
            for (RobloxInstance instance : instances) {
                if (instance.isInstalled()) count++;
            }
            return count;
        }
    }
}
