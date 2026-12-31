package com.aquatriage.module5_flood;

import android.app.Activity;
import android.app.Application;
import android.location.Location;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.aquatriage.General_Module.auth.FirebaseSession;
import com.aquatriage.R;
import com.aquatriage.core.LocationHelper;

/**
 * Globally monitors flood observations in the background and pops up the nearby
 * report toast on ANY active screen/activity in the app when a report is within 100 m.
 */
public final class FloodGlobalMonitor {

    private static FloodStore store;
    private static Activity resumedActivity;

    private FloodGlobalMonitor() {
    }

    public static void init(@NonNull Application application) {
        store = new FloodStore(application);
        store.startObservationSync(FloodGlobalMonitor::checkNearbyAndToast, error -> {});

        application.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {}
            @Override public void onActivityStarted(@NonNull Activity activity) {}
            @Override public void onActivityResumed(@NonNull Activity activity) {
                resumedActivity = activity;
                checkNearbyAndToast();
            }
            @Override public void onActivityPaused(@NonNull Activity activity) {
                if (resumedActivity == activity) {
                    resumedActivity = null;
                }
            }
            @Override public void onActivityStopped(@NonNull Activity activity) {}
            @Override public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {}
            @Override public void onActivityDestroyed(@NonNull Activity activity) {}
        });
    }

    private static void checkNearbyAndToast() {
        Activity activity = resumedActivity;
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        LocationHelper.fetchCurrentLocation(activity, new LocationHelper.Callback() {
            @Override
            public void onLocation(Location location) {
                runToast(activity, location);
            }

            @Override
            public void onUnavailable(Exception error) {
                runToast(activity, null);
            }
        });
    }

    private static void runToast(Activity activity, @Nullable Location location) {
        activity.runOnUiThread(() -> {
            if (resumedActivity != activity) return;
            FloodNearbyToast.checkAndShowNearbyToasts(
                    activity,
                    store.getObservations(),
                    store,
                    location,
                    observation -> {
                        String uid = FirebaseSession.currentUid();
                        if (store.confirmObservationByNearbyUser(observation.id, uid)) {
                            Toast.makeText(activity,
                                    R.string.m5_toast_confirmed_success,
                                    Toast.LENGTH_LONG).show();
                        }
                    }
            );
        });
    }
}
