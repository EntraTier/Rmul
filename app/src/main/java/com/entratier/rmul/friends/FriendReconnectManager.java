package com.entratier.rmul.friends;

import android.content.Context;
import android.content.SharedPreferences;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stores one optional friend target inside this RMUL installation's Android profile.
 *
 * Android separates application-private preferences between profiles. The saved value is
 * a public Roblox user ID only; this class never handles account credentials or cookies.
 */
public final class FriendReconnectManager {
    private static final String PREFERENCES_NAME = "friend_reconnect";
    private static final String KEY_FRIEND_USER_ID = "friend_user_id";
    private static final Pattern PROFILE_PATH =
            Pattern.compile("^/users/([0-9]{1,19})/profile/?$");

    private final SharedPreferences preferences;

    public FriendReconnectManager(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }
        preferences = context.getApplicationContext().getSharedPreferences(
                PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    /**
     * Accepts a positive numeric Roblox user ID or an official HTTPS profile URL.
     * Returns the normalized numeric ID or throws IllegalArgumentException.
     */
    public static String normalizeUserId(String input) {
        if (input == null) {
            throw new IllegalArgumentException("Enter a Roblox user ID or profile URL.");
        }

        String value = input.trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Enter a Roblox user ID or profile URL.");
        }

        if (value.matches("[0-9]{1,19}")) {
            return requirePositiveId(value);
        }

        final URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException exception) {
            throw new IllegalArgumentException("That profile URL is not valid.");
        }

        String host = uri.getHost();
        if (!uri.isAbsolute()
                || !"https".equalsIgnoreCase(uri.getScheme())
                || host == null
                || !("www.roblox.com".equalsIgnoreCase(host)
                    || "roblox.com".equalsIgnoreCase(host))
                || uri.getUserInfo() != null
                || uri.getPort() != -1
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "Use a numeric user ID or an official https://www.roblox.com profile URL.");
        }

        Matcher matcher = PROFILE_PATH.matcher(uri.getPath() == null ? "" : uri.getPath());
        if (!matcher.matches()) {
            throw new IllegalArgumentException(
                    "The URL must point to a Roblox user profile.");
        }
        return requirePositiveId(matcher.group(1));
    }

    private static String requirePositiveId(String value) {
        try {
            long id = Long.parseLong(value);
            if (id <= 0L) {
                throw new IllegalArgumentException("Roblox user ID must be greater than zero.");
            }
            return Long.toString(id);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Roblox user ID is outside the supported range.");
        }
    }

    public String saveFriendUserId(String input) {
        String normalized = normalizeUserId(input);
        preferences.edit().putString(KEY_FRIEND_USER_ID, normalized).apply();
        return normalized;
    }

    public String getSavedFriendUserId() {
        return preferences.getString(KEY_FRIEND_USER_ID, null);
    }

    public boolean clearSavedFriend() {
        return preferences.edit().remove(KEY_FRIEND_USER_ID).commit();
    }

    public static String profileUrl(String userId) {
        String normalized = normalizeUserId(userId);
        return "https://www.roblox.com/users/" + normalized + "/profile";
    }
}
