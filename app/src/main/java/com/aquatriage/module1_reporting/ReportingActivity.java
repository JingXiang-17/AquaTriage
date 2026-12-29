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
        // Water-leak reporting is a student/staff flow; admins triage instead.
        com.aquatriage.General_Module.model.User user =
                com.aquatriage.General_Module.CoreApp.auth().getCurrentUser();
        if (user != null && user.isAdmin()) {
            android.widget.Toast.makeText(this, R.string.reporting_students_only, android.widget.Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        setContentView(R.layout.activity_reporting);
        capturePermissions = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), grants -> {
            boolean camera = Boolean.TRUE.equals(grants.get(Manifest.permission.CAMERA));
            if (camera) show(new DoorSignCameraFragment(), false);
            else showPermissionRationale();
        });
        if (state == null) requestCapturePermissions();
        warmUpAiBackend();
    }

    /**
     * Render's free tier sleeps the backend after inactivity; a cold start takes
     * ~50 s. Pinging the root endpoint now wakes it while the user captures the
     * photo, so the triage request itself finds a warm server.
     */
    private void warmUpAiBackend() {
        new Thread(() -> {
            try {
                java.net.HttpURLConnection ping = (java.net.HttpURLConnection)
                        new java.net.URL(getString(R.string.ai_proxy_base_url)).openConnection();
                ping.setRequestMethod("GET");
                ping.setConnectTimeout(15_000);
                ping.setReadTimeout(20_000);
                ping.getResponseCode();
                ping.disconnect();
            } catch (Exception ignored) {
                // best-effort: triage handles a cold server with its own timeout
            }
        }, "m1-ai-warmup").start();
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
        transaction.setCustomAnimations(
                R.anim.fade_through_enter, R.anim.fade_through_exit,
                R.anim.fade_through_enter, R.anim.fade_through_exit);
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
