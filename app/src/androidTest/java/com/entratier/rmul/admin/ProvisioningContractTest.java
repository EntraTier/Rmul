package com.entratier.rmul.admin;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Parcelable;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public final class ProvisioningContractTest {

    @Test
    @SuppressWarnings("deprecation")
    public void provisioningExtraContainsComponentNameParcelable() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Intent intent = ProvisioningIntents.createManagedProfileIntent(context);

        assertEquals(
                DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE,
                intent.getAction());

        Parcelable extra = intent.getParcelableExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME);
        assertTrue("Expected a ComponentName Parcelable", extra instanceof ComponentName);
        assertEquals(new ComponentName(context, RmulAdminReceiver.class), extra);
    }

    @Test
    public void getProvisioningModeReturnsManagedProfileWhenAllowed() {
        Intent request = new Intent(DevicePolicyManager.ACTION_GET_PROVISIONING_MODE);
        ArrayList<Integer> allowedModes = new ArrayList<>();
        allowedModes.add(DevicePolicyManager.PROVISIONING_MODE_MANAGED_PROFILE);
        request.putIntegerArrayListExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_ALLOWED_PROVISIONING_MODES,
                allowedModes);

        Instrumentation.ActivityResult result =
                ProvisioningModeActivity.createManagedProfileModeResult(request);

        assertEquals(Activity.RESULT_OK, result.getResultCode());
        assertNotNull(result.getResultData());
        assertEquals(
                DevicePolicyManager.PROVISIONING_MODE_MANAGED_PROFILE,
                result.getResultData().getIntExtra(
                        DevicePolicyManager.EXTRA_PROVISIONING_MODE, -1));
    }

    @Test
    public void getProvisioningModeRejectsManagedProfileWhenNotAllowed() {
        Intent request = new Intent(DevicePolicyManager.ACTION_GET_PROVISIONING_MODE);
        ArrayList<Integer> allowedModes = new ArrayList<>();
        allowedModes.add(DevicePolicyManager.PROVISIONING_MODE_FULLY_MANAGED_DEVICE);
        request.putIntegerArrayListExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_ALLOWED_PROVISIONING_MODES,
                allowedModes);

        Instrumentation.ActivityResult result =
                ProvisioningModeActivity.createManagedProfileModeResult(request);

        assertEquals(Activity.RESULT_CANCELED, result.getResultCode());
    }
}
