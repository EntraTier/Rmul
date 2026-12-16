package com.entratier.rmul.admin;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.admin.DevicePolicyManager;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

import java.util.ArrayList;

public final class ProvisioningModeActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String action = getIntent() == null ? null : getIntent().getAction();

        if (DevicePolicyManager.ACTION_GET_PROVISIONING_MODE.equals(action)) {
            onGetProvisioningMode(getIntent());
            return;
        }

        if (DevicePolicyManager.ACTION_ADMIN_POLICY_COMPLIANCE.equals(action)) {
            // RMUL declares no device-admin policies, so there are no extra compliance
            // requirements to present during the system setup flow.
            setResult(RESULT_OK);
            finish();
            return;
        }

        setResult(RESULT_CANCELED);
        finish();
    }

    private void onGetProvisioningMode(Intent request) {
        Instrumentation.ActivityResult result = createManagedProfileModeResult(request);
        setResult(result.getResultCode(), result.getResultData());
        finish();
    }

    static Instrumentation.ActivityResult createManagedProfileModeResult(Intent request) {
        if (!isManagedProfileModeAllowed(request)) {
            return new Instrumentation.ActivityResult(RESULT_CANCELED, null);
        }

        Intent resultData = new Intent();
        resultData.putExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_MODE,
                DevicePolicyManager.PROVISIONING_MODE_MANAGED_PROFILE);
        return new Instrumentation.ActivityResult(RESULT_OK, resultData);
    }

    private static boolean isManagedProfileModeAllowed(Intent request) {
        if (request == null || Build.VERSION.SDK_INT < 29) return true;

        ArrayList<Integer> allowedModes = request.getIntegerArrayListExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_ALLOWED_PROVISIONING_MODES);
        return allowedModes == null
                || allowedModes.contains(DevicePolicyManager.PROVISIONING_MODE_MANAGED_PROFILE);
    }
}
