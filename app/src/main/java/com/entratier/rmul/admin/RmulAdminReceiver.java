package com.entratier.rmul.admin;

import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public final class RmulAdminReceiver extends DeviceAdminReceiver {
    private static final String TAG = "RmulAdminReceiver";

    @Override
    public void onProfileProvisioningComplete(Context context, Intent intent) {
        super.onProfileProvisioningComplete(context, intent);

        DevicePolicyManager dpm =
                (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (dpm == null || !dpm.isProfileOwnerApp(context.getPackageName())) {
            Log.w(TAG, "Provisioning callback arrived, but RMUL is not profile owner.");
            return;
        }

        ComponentName adminComponent =
                new ComponentName(context, RmulAdminReceiver.class);
        try {
            // A newly provisioned work profile remains hidden until its owner enables it.
            dpm.setProfileEnabled(adminComponent);
        } catch (RuntimeException exception) {
            Log.e(TAG, "Android did not allow RMUL to enable the work profile.", exception);
            return;
        }

        // Try to open the copy installed inside the work profile. If Android restricts
        // background activity launches, the launcher icon remains available in that profile.
        Intent launchIntent =
                context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            try {
                context.startActivity(launchIntent);
            } catch (RuntimeException exception) {
                Log.i(TAG, "Open RMUL from the work-profile app drawer.", exception);
            }
        }
    }
}
