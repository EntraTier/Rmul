package com.entratier.rmul.admin;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

public final class ProvisioningIntents {
    private ProvisioningIntents() {
    }

    public static Intent createManagedProfileIntent(Context context) {
        ComponentName adminComponent =
                new ComponentName(context, RmulAdminReceiver.class);
        Intent provisioningIntent =
                new Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE);

        // ManagedProvisioning reads this field as a ComponentName Parcelable.
        provisioningIntent.putExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
                adminComponent);
        return provisioningIntent;
    }
}
