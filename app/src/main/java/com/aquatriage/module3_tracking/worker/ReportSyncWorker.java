package com.aquatriage.module3_tracking.worker;

import android.content.Context;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.aquatriage.module3_tracking.data.local.AquaTriageDatabase;
import com.aquatriage.module3_tracking.data.local.OfflineReportDao;
import com.aquatriage.module3_tracking.data.local.OfflineReportEntity;
import com.aquatriage.module3_tracking.data.remote.MediaUploadManager;
import com.aquatriage.module3_tracking.model.DefectReport;

import java.util.Collections;
import java.util.List;

/**
 * WorkManager worker that uploads queued offline reports and local media files
 * to cloud storage and Firestore, cleaning up local files and Room rows only after
 * confirmed upload and persistence succeed.
 */
public class ReportSyncWorker extends Worker {

    private static final String TAG = "ReportSyncWorker";
    public static final String KEY_LOCAL_REPORT_ID = "local_report_id";
    private static final String COLLECTION_REPORTS = "reports";

    public ReportSyncWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context appContext = getApplicationContext();
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            try {
                FirebaseApp.initializeApp(appContext);
            } catch (Exception ignored) {
            }
        }
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            Log.w(TAG, "Firebase is not initialized; retrying sync later.");
            return Result.retry();
        }

        OfflineReportDao dao = AquaTriageDatabase.getInstance(appContext).offlineReportDao();
        long targetLocalId = getInputData().getLong(KEY_LOCAL_REPORT_ID, -1L);

        List<OfflineReportEntity> itemsToSync;
        if (targetLocalId > 0L) {
            OfflineReportEntity single = dao.getById(targetLocalId);
            itemsToSync = single != null ? Collections.singletonList(single) : Collections.emptyList();
        } else {
            itemsToSync = dao.getAllQueuedSync();
        }

        if (itemsToSync.isEmpty()) {
            return Result.success();
        }

        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        boolean anyRetryableFailure = false;
        boolean anyNonRetryableFailure = false;

        for (OfflineReportEntity entity : itemsToSync) {
            try {
                dao.updateSyncState(
                        entity.getLocalId(),
                        OfflineReportEntity.SYNC_STATE_SYNCING,
                        System.currentTimeMillis()
                );

                String doorSignUrl = "";
                if (!TextUtils.isEmpty(entity.getDoorSignLocalPath())) {
                    doorSignUrl = MediaUploadManager.uploadIfLocal(
                            appContext,
                            entity.getDoorSignLocalPath(),
                            "image/jpeg",
                            entity.getClientReportId()
                    );
                }

                String faultVideoUrl = "";
                if (!TextUtils.isEmpty(entity.getFaultVideoLocalPath())) {
                    faultVideoUrl = MediaUploadManager.uploadIfLocal(
                            appContext,
                            entity.getFaultVideoLocalPath(),
                            "video/mp4",
                            entity.getClientReportId()
                    );
                }

                DefectReport report = entity.toDefectReport(doorSignUrl, faultVideoUrl);
                Tasks.await(
                        firestore.collection(COLLECTION_REPORTS)
                                .document(report.getReportId())
                                .set(report)
                );

                // Confirmed upload & Firestore commit: delete temporary local files first, then remove Room row.
                MediaUploadManager.deleteLocalFileIfOwned(appContext, entity.getDoorSignLocalPath());
                MediaUploadManager.deleteLocalFileIfOwned(appContext, entity.getFaultVideoLocalPath());
                dao.deleteById(entity.getLocalId());
            } catch (MediaUploadManager.NonRetryableException e) {
                Log.w(TAG, "Non-retryable sync failure for offline report localId="
                        + entity.getLocalId(), e);
                dao.markSyncFailed(
                        entity.getLocalId(),
                        OfflineReportEntity.SYNC_STATE_FAILED,
                        e.getMessage() != null ? e.getMessage() : "Permanent upload error",
                        System.currentTimeMillis()
                );
                anyNonRetryableFailure = true;
            } catch (Exception e) {
                Log.w(TAG, "Failed to sync offline report localId=" + entity.getLocalId(), e);
                dao.markSyncFailed(
                        entity.getLocalId(),
                        OfflineReportEntity.SYNC_STATE_FAILED,
                        e.getMessage() != null ? e.getMessage() : "Sync error",
                        System.currentTimeMillis()
                );
                anyRetryableFailure = true;
            }
        }

        if (anyRetryableFailure) {
            return Result.retry();
        }
        return anyNonRetryableFailure ? Result.failure() : Result.success();
    }
}
