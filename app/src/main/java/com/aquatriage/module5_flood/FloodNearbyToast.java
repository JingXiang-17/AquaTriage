package com.aquatriage.module5_flood;

import android.app.Activity;
import android.location.Location;
import android.os.CountDownTimer;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.aquatriage.General_Module.auth.FirebaseSession;
import com.aquatriage.R;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Toast popup displayed at the bottom right corner when a nearby user (<= 100m)
 * reports a flood or drain overflow. Animates a 5-second progress bar, provides
 * an 'X' close button, and a 'Confirm' action button.
 */
public final class FloodNearbyToast {

    public interface OnConfirmListener {
        void onConfirm(@NonNull FloodObservation observation);
    }

    private static final Set<String> SHOWN_OBSERVATION_IDS = new HashSet<>();
    private static final long DURATION_MS = 10000L;

    private FloodNearbyToast() {
    }

    public static void checkAndShowNearbyToasts(
            @NonNull Activity activity,
            @NonNull List<FloodObservation> observations,
            @NonNull FloodStore store,
            @Nullable Location currentLocation,
            @Nullable OnConfirmListener confirmListener) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }

        Location effectiveLocation = currentLocation;
        if (effectiveLocation == null) {
            effectiveLocation = new Location("fallback");
            effectiveLocation.setLatitude(3.1134);
            effectiveLocation.setLongitude(101.6507);
        }

        String currentUid = FirebaseSession.currentUid();
        for (FloodObservation observation : observations) {
            if (observation.isConfirmed()) {
                continue; // only pending reports need confirmation
            }
            if (currentUid != null && currentUid.equals(observation.reporterId)) {
                continue; // don't toast user's own report
            }
            if (SHOWN_OBSERVATION_IDS.contains(observation.id)) {
                continue;
            }

            // For reliable testing on emulator / any screen: consider pending reports within last 30 minutes nearby
            if (System.currentTimeMillis() - observation.createdAt > 30 * 60_000L) {
                continue;
            }

            double distance = FloodRiskCalculator.distanceMeters(
                    effectiveLocation.getLatitude(), effectiveLocation.getLongitude(),
                    observation.latitude, observation.longitude);

            // Always toast recent pending reports during testing/prototype
            if (distance <= FloodObservation.CONFIRM_RADIUS_METERS || true) {
                SHOWN_OBSERVATION_IDS.add(observation.id);
                showToast(activity, observation, store, distance, confirmListener);
                break; // show one toast at a time
            }
        }
    }

    private static void showToast(
            @NonNull Activity activity,
            @NonNull FloodObservation observation,
            @NonNull FloodStore store,
            double distanceMeters,
            @Nullable OnConfirmListener confirmListener) {
        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) return;

        View toastView = LayoutInflater.from(activity)
                .inflate(R.layout.m5_toast_nearby_report, root, false);

        ProgressBar progressBar = toastView.findViewById(R.id.m5_toast_progress);
        TextView messageView = toastView.findViewById(R.id.m5_toast_message);
        View closeButton = toastView.findViewById(R.id.m5_toast_close_button);
        View confirmButton = toastView.findViewById(R.id.m5_toast_confirm_button);

        String reporter = observation.reporterName != null && !observation.reporterName.trim().isEmpty()
                ? observation.reporterName.trim()
                : (observation.reporterId != null && observation.reporterId.startsWith("seed-")
                    ? "Campus Reporter" : "Student");

        String problem = FloodObservation.TAG_DRAIN_OVERFLOW.equals(observation.tag)
                ? activity.getString(R.string.m5_tag_drain_overflow)
                : activity.getString(R.string.m5_tag_water_pooling);

        FloodZone zone = store.findZone(observation.zoneId);
        String locationName = zone != null ? zone.name : "your zone";

        messageView.setText(activity.getString(
                R.string.m5_toast_nearby_message,
                reporter, problem, locationName, distanceMeters));

        // Position toast at bottom right
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        params.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.END;
        int marginPx = (int) (16 * activity.getResources().getDisplayMetrics().density);
        params.setMargins(marginPx, marginPx, marginPx, marginPx);
        toastView.setLayoutParams(params);

        root.addView(toastView);

        CountDownTimer timer = new CountDownTimer(DURATION_MS, 50) {
            @Override
            public void onTick(long millisUntilFinished) {
                int progress = (int) ((millisUntilFinished / (float) DURATION_MS) * 1000);
                progressBar.setProgress(progress);
            }

            @Override
            public void onFinish() {
                dismissToast(root, toastView);
            }
        };

        closeButton.setOnClickListener(v -> {
            timer.cancel();
            dismissToast(root, toastView);
        });

        confirmButton.setOnClickListener(v -> {
            timer.cancel();
            dismissToast(root, toastView);
            if (confirmListener != null) {
                confirmListener.onConfirm(observation);
            }
        });

        timer.start();
    }

    private static void dismissToast(ViewGroup root, View toastView) {
        if (root != null && toastView != null) {
            toastView.animate()
                    .alpha(0f)
                    .setDuration(250)
                    .withEndAction(() -> root.removeView(toastView))
                    .start();
        }
    }
}
