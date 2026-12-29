package com.aquatriage.module5_flood;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.aquatriage.R;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

/**
 * Receives real FCM high-priority flood alerts pushed by the Cloud Functions
 * server (FR-7 / NFR-3). Posts the same heads-up notification style as the
 * local dispatcher and records the measured end-to-end latency — breach
 * timestamp on the server vs. receive time here — in the alert log.
 */
public class FloodFcmService extends FirebaseMessagingService {

    private static final String TAG = "FloodFcmService";
    private static final int NOTIFICATION_ID = 503;

    @Override
    public void onMessageReceived(RemoteMessage message) {
        if (message.getNotification() == null && message.getData().isEmpty()) {
            return;
        }
        String zoneId = message.getData().get("zoneId");
        String zoneName = message.getData().get("zoneName");
        String breachAtRaw = message.getData().get("breachAt");

        long receivedAt = System.currentTimeMillis();
        long latencyMillis = -1;
        if (breachAtRaw != null) {
            try {
                latencyMillis = receivedAt - Long.parseLong(breachAtRaw);
            } catch (NumberFormatException ignored) {
                // latency stays unknown
            }
        }

        RemoteMessage.Notification notification = message.getNotification();
        String title = notification != null && notification.getTitle() != null
                ? notification.getTitle()
                : getString(R.string.m5_notification_critical_title,
                        zoneName == null ? "" : zoneName);
        String body = notification != null && notification.getBody() != null
                ? notification.getBody()
                : getString(R.string.m5_notification_critical_body);

        postNotification(zoneId, title, body);
        recordAlert(zoneId, zoneName, breachAtRaw, latencyMillis);
        Log.d(TAG, "FCM alert received" + (latencyMillis >= 0
                ? " (end-to-end " + latencyMillis + " ms)" : ""));
    }

    @Override
    public void onNewToken(String token) {
        Log.d(TAG, "New FCM registration token: " + token);
        // Topic delivery needs no token; per-user targeting would send it to the
        // server once accounts are wired to Firebase Auth.
    }

    private boolean postNotification(String zoneId, String title, String body) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "Flood alert received but not shown because notification permission is denied.");
            return false;
        }
        ensureChannel();
        Intent intent = new Intent(this, FloodZoneDetailActivity.class);
        if (zoneId != null) {
            intent.putExtra(FloodZoneDetailActivity.EXTRA_ZONE_ID, zoneId);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this,
                FloodAlertDispatcher.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_warning)
                .setColor(ContextCompat.getColor(this, R.color.aqua_error))
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);
        NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, builder.build());
        return true;
    }

    /** Same high-importance channel as the local dispatcher (skill R8.1). */
    private void ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                FloodAlertDispatcher.CHANNEL_ID,
                getString(R.string.m5_notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(getString(R.string.m5_notification_channel_description));
        NotificationManagerCompat.from(this).createNotificationChannel(channel);
    }

    private void recordAlert(String zoneId, String zoneName, String breachAtRaw,
                             long latencyMillis) {
        try {
            FloodStore store = new FloodStore(this);
            long breachAt = breachAtRaw != null ? Long.parseLong(breachAtRaw)
                    : System.currentTimeMillis();
            store.addAlert(new FloodStore.FloodAlert(
                    zoneId == null ? "unknown" : zoneId,
                    zoneName == null ? "" : zoneName,
                    FloodRiskCalculator.RiskLevel.CRITICAL,
                    System.currentTimeMillis(),
                    latencyMillis >= 0 ? latencyMillis : 0));
        } catch (IllegalStateException | NumberFormatException exception) {
            Log.w(TAG, "Could not record FCM alert: " + exception.getMessage());
        }
    }
}
