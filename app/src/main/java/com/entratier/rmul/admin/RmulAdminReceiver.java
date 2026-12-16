package com.entratier.rmul.admin;

import android.app.admin.DeviceAdminReceiver;

/**
 * Receiver registered by Android during managed-profile provisioning.
 *
 * RMUL intentionally keeps policy scope minimal. It does not impose device
 * restrictions, inspect other apps' private data, or attempt to defeat OS policy.
 */
public final class RmulAdminReceiver extends DeviceAdminReceiver {
}
