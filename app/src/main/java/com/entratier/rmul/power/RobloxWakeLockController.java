package com.entratier.rmul.power;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.PowerManager;

/**
 * Optional, short-lived CPU wake lock around a Roblox launch.
 *
 * The setting is stored in this RMUL install's private preferences, which are isolated
 * by Android profile. The lock never keeps the display on. A bounded timeout is used
 * as a safety net if RMUL cannot return to release it normally.
 */
public final class RobloxWakeLockController {
    private static final String PREFERENCES_NAME = "roblox_wake_lock";
    private static final String KEY_ENABLED = "auto_wake_lock_enabled";
    private static final long MAX_LOCK_DURATION_MS = 60L * 60L * 1000L;
    private static final String WAKE_LOCK_TAG = "RMUL:RobloxSession";

    private final SharedPreferences preferences;
    private final PowerManager.WakeLock wakeLock;

    public RobloxWakeLockController(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        Context appContext = context.getApplicationContext();
        preferences = appContext.getSharedPreferences(
                PREFERENCES_NAME, Context.MODE_PRIVATE);

        PowerManager powerManager =
                (PowerManager) appContext.getSystemService(Context.POWER_SERVICE);

        if (powerManager == null) {
            wakeLock = null;
        } else {
            wakeLock = powerManager.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG);
            wakeLock.setReferenceCounted(false);
        }
    }

    public boolean isEnabled() {
        return preferences.getBoolean(KEY_ENABLED, false);
    }

    /**
     * Disabling the feature immediately releases any active lock.
     */
    public void setEnabled(boolean enabled) {
        preferences.edit().putBoolean(KEY_ENABLED, enabled).apply();
        if (!enabled) {
            release();
        }
    }

    /**
     * Acquires a CPU-only lock for at most 60 minutes after a successful Roblox
     * launch request. Returns false when the feature is disabled or acquisition fails.
     */
    public boolean acquireForRobloxLaunch() {
        if (!isEnabled() || wakeLock == null) {
            return false;
        }

        try {
            if (wakeLock.isHeld()) {
                wakeLock.release();
            }
            wakeLock.acquire(MAX_LOCK_DURATION_MS);
            return wakeLock.isHeld();
        } catch (RuntimeException exception) {
            return false;
        }
    }

    /**
     * Safe to call repeatedly, including from Activity lifecycle callbacks.
     */
    public void release() {
        if (wakeLock == null) {
            return;
        }

        try {
            if (wakeLock.isHeld()) {
                wakeLock.release();
            }
        } catch (RuntimeException ignored) {
            // The system may already have timed out or invalidated the lock.
        }
    }

    public boolean isHeld() {
        try {
            return wakeLock != null && wakeLock.isHeld();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public static long getMaxLockDurationMs() {
        return MAX_LOCK_DURATION_MS;
    }
}
