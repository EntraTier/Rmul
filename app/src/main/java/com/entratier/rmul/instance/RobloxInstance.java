package com.entratier.rmul.instance;

import android.content.ComponentName;
import android.os.UserHandle;

/**
 * One Roblox installation associated with one currently accessible Android profile.
 * The UserHandle and launch component are runtime-only references.
 */
public final class RobloxInstance {
    public enum Status {
        INSTALLED,
        NOT_INSTALLED,
        ACCESS_BLOCKED,
        PROFILE_UNAVAILABLE
    }

    private final String displayName;
    private final String profileLabel;
    private final UserHandle userHandle;
    private final boolean currentProfile;
    private final Status status;
    private final ComponentName launchComponent;
    private final String detail;

    public RobloxInstance(
            String displayName,
            String profileLabel,
            UserHandle userHandle,
            boolean currentProfile,
            Status status,
            ComponentName launchComponent,
            String detail) {
        this.displayName = displayName;
        this.profileLabel = profileLabel;
        this.userHandle = userHandle;
        this.currentProfile = currentProfile;
        this.status = status;
        this.launchComponent = launchComponent;
        this.detail = detail;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getProfileLabel() {
        return profileLabel;
    }

    public UserHandle getUserHandle() {
        return userHandle;
    }

    public boolean isCurrentProfile() {
        return currentProfile;
    }

    public Status getStatus() {
        return status;
    }

    public ComponentName getLaunchComponent() {
        return launchComponent;
    }

    public String getDetail() {
        return detail;
    }

    public boolean isInstalled() {
        return status == Status.INSTALLED && launchComponent != null;
    }

    public boolean isLaunchable() {
        return isInstalled();
    }
}
