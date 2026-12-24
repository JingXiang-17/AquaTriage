package com.aquatriage.module1_reporting;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.aquatriage.R;

public class ReportingActivity extends AppCompatActivity {
    private ActivityResultLauncher<String[]> capturePermissions;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_reporting);
        capturePermissions = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), grants -> {
            boolean camera = Boolean.TRUE.equals(grants.get(Manifest.permission.CAMERA));
            if (camera) show(new DoorSignCameraFragment(), false);
            else showPermissionRationale();
        });
        if (state == null) requestCapturePermissions();
    }

    private void requestCapturePermissions() {
        boolean camera = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
        boolean location = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (camera && location) show(new DoorSignCameraFragment(), false);
        else showPermissionRationale();
    }

    private void showPermissionRationale() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.capture_permission_title)
                .setMessage(R.string.capture_permission_reason)
                .setNegativeButton(R.string.cancel, (dialog, which) -> finish())
                .setPositiveButton(R.string.continue_label, (dialog, which) ->
                        capturePermissions.launch(new String[]{Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION}))
                .show();
    }

    public void show(Fragment fragment, boolean addToBackStack) { show(fragment, addToBackStack, null); }

    public void show(Fragment fragment, boolean addToBackStack, Bundle args) {
        if (args != null) fragment.setArguments(args);
        com.google.android.material.appbar.MaterialToolbar toolbar = findViewById(R.id.reporting_toolbar);
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        toolbar.setNavigationContentDescription(R.string.report_cancel);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setVisibility(
                fragment instanceof DoorSignCameraFragment || fragment instanceof FaultVideoCameraFragment
                        || fragment instanceof MediaPreviewFragment ? android.view.View.GONE : android.view.View.VISIBLE);
        androidx.fragment.app.FragmentTransaction transaction = getSupportFragmentManager()
                .beginTransaction().replace(R.id.reporting_fragment_container, fragment);
        if (addToBackStack) transaction.addToBackStack(null);
        transaction.commit();
    }

    public ReportFlowViewModel flow() {
        return new androidx.lifecycle.ViewModelProvider(this).get(ReportFlowViewModel.class);
    }

    public void continueAfterPhoto() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Use your location")
                    .setMessage("Location helps the maintenance team find the reported fault.")
                    .setNegativeButton("Skip", (d, w) -> show(new FaultVideoCameraFragment(), false))
                    .setPositiveButton("Continue", (d, w) -> capturePermissions.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}))
                    .show();
        } else {
            show(new FaultVideoCameraFragment(), false);
        }
    }
}
