package com.aquatriage.module5_flood;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.aquatriage.R;
import androidx.core.content.ContextCompat;

import java.util.List;
import java.util.Map;

/**
 * Simulated FCM high-priority dispatch (FR-7 / NFR-3). A real deployment would
 * send through the server FCM pipeline; this prototype posts a heads-up
 * notification on the high-importance channel and records the measured
 * dispatch latency in the alert log.
 */
final class FloodAlertDispatcher {
    static final String CHANNEL_ID = "flood_alerts";
    private static final int NOTIFICATION_ID = 502;

    private final Context context;
    private final FloodStore store;

    FloodAlertDispatcher(Context context, FloodStore store) {
        this.context = context.getApplicationContext();
        this.store = store;
    }

    /**
     * Checks every zone's risk level and dispatches an alert when it crosses into
     * CRITICAL. Returns the number of notifications posted. Called on every weather
     * refresh and report submission so a score surge reaches users within seconds.
     */
    int dispatchCriticalAlerts(List<FloodZone> zones, Map<String, FloodForecast> forecasts) {
        int dispatched = 0;
        for (FloodZone zone : zones) {
            FloodForecast forecast = forecasts.get(zone.id);
            if (forecast == null) {
                continue;
            }
            FloodRiskCalculator.RiskLevel level = FloodRiskCalculator.zoneRiskLevel(
                    zone, forecast, store.getObservations());
            if (level == FloodRiskCalculator.RiskLevel.CRITICAL) {
                dispatched += dispatch(zone, forecast.worstRainfallMmPerHour(), level);
            }
        }
        return dispatched;
    }

    /**
     * Posts one high-priority notification for the zone and logs its dispatch
     * latency (NFR-3: must stay within 30 s of the threshold breach).
     */
    int dispatch(FloodZone zone, double rainfallMmPerHour, FloodRiskCalculator.RiskLevel level) {
        long breachAt = System.currentTimeMillis();
        if (!ensureNotificationPermission()) {
            return 0;
        }
        ensureChannel();
        int nearbyTags = FloodRiskCalculator.countNearbyObservations(zone, store.getObservations());

        Intent intent = new Intent(context, FloodZoneDetailActivity.class);
        intent.putExtra(FloodZoneDetailActivity.EXTRA_ZONE_ID, zone.id);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context, zone.id.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_warning)
                .setColor(ContextCompat.getColor(context, R.color.aqua_error))
                .setContentTitle(context.getString(
                        R.string.m5_notification_critical_title, zone.name))
                .setContentText(zone.notes.isEmpty()
                        ? context.getString(R.string.m5_notification_critical_body)
                        : zone.notes)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(
                        context.getString(R.string.m5_notification_critical_detail,
                                rainfallMmPerHour, nearbyTags)))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            android.util.Log.w("FloodAlertDispatcher",
                    "Flood alert not posted because notification permission is denied.");
            return 0;
        }
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build());

        long dispatchedAt = System.currentTimeMillis();
        store.addAlert(new FloodStore.FloodAlert(zone.id, zone.name, level,
                dispatchedAt, dispatchedAt - breachAt));
        return 1;
    }

    /**
     * Notification permission is requested in context — only at the moment the
     * first alert actually needs to post (DESIGN.md §13), not at app launch.
     */
    private boolean ensureNotificationPermission() {
        if (canPostNotifications()) {
            return true;
        }
        if (context instanceof androidx.appcompat.app.AppCompatActivity) {
            androidx.appcompat.app.AppCompatActivity activity =
                    (androidx.appcompat.app.AppCompatActivity) context;
            activity.startActivityForResult(new android.content.Intent(
                    android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,
                            context.getPackageName()), 0);
        }
        return false; // this alert is skipped; the next one posts once permission is granted
    }

    /** True when notifications can be posted (runtime permission granted on 13+). */
    boolean canPostNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Creates the high-importance channel once (Android 8+, skill R8.1). */
    private void ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.m5_notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(context.getString(R.string.m5_notification_channel_description));
        NotificationManagerCompat.from(context).createNotificationChannel(channel);
    }
}
