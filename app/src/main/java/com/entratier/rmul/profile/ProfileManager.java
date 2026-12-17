package com.entratier.rmul.profile;

import android.content.pm.LauncherApps;
import android.os.Build;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Discovers only the Android profiles exposed to this app by LauncherApps.
 * UserHandle values are runtime-only and must never be persisted.
 */
public final class ProfileManager {
    private final LauncherApps launcherApps;
    private final UserManager userManager;

    public ProfileManager(LauncherApps launcherApps, UserManager userManager) {
        this.launcherApps = launcherApps;
        this.userManager = userManager;
    }

    public Discovery discover() {
        UserHandle current = Process.myUserHandle();
        if (launcherApps == null) {
            List<Profile> currentOnly = new ArrayList<>();
            currentOnly.add(new Profile(current, "Current profile", "Main", true));
            return new Discovery(currentOnly, "Android's LauncherApps service is unavailable.");
        }

        List<UserHandle> handles;
        String warning = null;
        try {
            handles = new ArrayList<>(launcherApps.getProfiles());
        } catch (SecurityException exception) {
            handles = new ArrayList<>();
            warning = "Android restricted profile discovery. Only the current profile is shown.";
        } catch (RuntimeException exception) {
            handles = new ArrayList<>();
            warning = "Android could not list associated profiles. Only the current profile is shown.";
        }

        handles.removeAll(Collections.singleton(null));
        handles.remove(current);
        handles.add(0, current);

        boolean currentIsManaged = Build.VERSION.SDK_INT >= 30
                && userManager != null && userManager.isManagedProfile();

        List<Profile> profiles = new ArrayList<>();
        int secondaryNumber = 0;
        for (UserHandle handle : handles) {
            boolean isCurrent = current.equals(handle);
            String profileLabel;
            String displayName;
            if (isCurrent && currentIsManaged) {
                profileLabel = "Work profile (current RMUL copy)";
                displayName = "Secondary";
            } else if (isCurrent) {
                profileLabel = "Personal profile";
                displayName = "Main";
            } else {
                secondaryNumber++;
                profileLabel = secondaryNumber == 1
                        ? "Work / associated profile"
                        : "Work / associated profile " + secondaryNumber;
                displayName = secondaryNumber == 1
                        ? "Secondary"
                        : "Secondary " + secondaryNumber;
            }
            profiles.add(new Profile(handle, profileLabel, displayName, isCurrent));
        }

        if (warning == null && currentIsManaged) {
            warning = "This RMUL copy is inside a managed profile. Android exposes only this profile to it.";
        } else if (warning == null && profiles.size() == 1) {
            warning = "Only the current profile is accessible to this RMUL copy.";
        } else if (warning == null) {
            warning = "Android exposed " + profiles.size()
                    + " associated profiles to this RMUL copy.";
        }

        return new Discovery(profiles, warning);
    }

    public static final class Profile {
        private final UserHandle userHandle;
        private final String label;
        private final String displayName;
        private final boolean current;

        Profile(UserHandle userHandle, String label, String displayName, boolean current) {
            this.userHandle = userHandle;
            this.label = label;
            this.displayName = displayName;
            this.current = current;
        }

        public UserHandle getUserHandle() {
            return userHandle;
        }

        public String getLabel() {
            return label;
        }

        public String getDisplayName() {
            return displayName;
        }

        public boolean isCurrent() {
            return current;
        }
    }

    public static final class Discovery {
        private final List<Profile> profiles;
        private final String message;

        Discovery(List<Profile> profiles, String message) {
            this.profiles = Collections.unmodifiableList(new ArrayList<>(profiles));
            this.message = message;
        }

        public List<Profile> getProfiles() {
            return profiles;
        }

        public String getMessage() {
            return message;
        }
    }
}
