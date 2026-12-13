package com.aquatriage.module3_tracking.worker;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

/**
 * Schedules background and immediate offline report synchronization via WorkManager
 * with connected-network constraints and exponential backoff (FR-9).
 */
public final class OfflineSyncScheduler {

    public static final String UNIQUE_AUTO_SYNC_WORK = "aquatriage_auto_offline_sync";
    private static final String UNIQUE_SINGLE_PREFIX = "aquatriage_single_sync_";
    private static final long INITIAL_BACKOFF_SECONDS = 15L;

    private OfflineSyncScheduler() {
    }

    /**
     * Enqueues a connected-network background sync for all queued offline reports.
     */
    public static void enqueueAutoSync(@NonNull Context context) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(ReportSyncWorker.class)
                .setConstraints(constraints)
                .setBackoffCriteria(
                        BackoffPolicy.EXPONENTIAL,
                        INITIAL_BACKOFF_SECONDS,
                        TimeUnit.SECONDS
                )
                .addTag(UNIQUE_AUTO_SYNC_WORK)
                .build();

        WorkManager.getInstance(context.getApplicationContext())
                .enqueueUniqueWork(
                        UNIQUE_AUTO_SYNC_WORK,
                        ExistingWorkPolicy.REPLACE,
                        request
                );
    }

    /**
     * Enqueues an immediate sync request for a single queued Room report when the user taps "Retry now".
     */
    public static void enqueueImmediateSyncForReport(@NonNull Context context, long localId) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        Data inputData = new Data.Builder()
                .putLong(ReportSyncWorker.KEY_LOCAL_REPORT_ID, localId)
                .build();

        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(ReportSyncWorker.class)
                .setConstraints(constraints)
                .setInputData(inputData)
                .setBackoffCriteria(
                        BackoffPolicy.EXPONENTIAL,
                        INITIAL_BACKOFF_SECONDS,
                        TimeUnit.SECONDS
                )
                .addTag(UNIQUE_SINGLE_PREFIX + localId)
                .build();

        WorkManager.getInstance(context.getApplicationContext())
                .enqueueUniqueWork(
                        UNIQUE_SINGLE_PREFIX + localId,
                        ExistingWorkPolicy.REPLACE,
                        request
                );
    }

    public static void cancelAll(@NonNull Context context) {
        WorkManager.getInstance(context.getApplicationContext()).cancelAllWorkByTag(UNIQUE_AUTO_SYNC_WORK);
    }
}
