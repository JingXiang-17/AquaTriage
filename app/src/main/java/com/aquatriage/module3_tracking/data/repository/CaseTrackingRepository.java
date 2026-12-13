package com.aquatriage.module3_tracking.data.repository;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.aquatriage.module3_tracking.data.local.AquaTriageDatabase;
import com.aquatriage.module3_tracking.data.local.OfflineReportDao;
import com.aquatriage.module3_tracking.data.local.OfflineReportEntity;
import com.aquatriage.module3_tracking.data.remote.MediaUploadManager;
import com.aquatriage.module3_tracking.model.DefectReport;
import com.aquatriage.module3_tracking.model.TicketStatus;
import com.aquatriage.module3_tracking.worker.OfflineSyncScheduler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Central repository for Module 3 (Case Tracking, Resolution & Offline Fallback).
 * Coordinates Room SQLite offline persistence, WorkManager sync scheduling,
 * real-time Firestore snapshot listeners, admin resolution validation, and
 * atomic Firestore transactions for community verification (FR-6, FR-9).
 */
public class CaseTrackingRepository {

    public static final String COLLECTION_REPORTS = "reports";
    public static final int REOPEN_VOTE_THRESHOLD = 2;

    private static volatile CaseTrackingRepository instance;

    private final Context appContext;
    private final OfflineReportDao offlineReportDao;
    private final ExecutorService ioExecutor;
    private final Handler mainHandler;

    public interface SaveOfflineCallback {
        void onSaved(long localId);

        void onError(@NonNull Exception e);
    }

    public interface ReportsListener {
        void onReportsUpdated(@NonNull List<DefectReport> reports);

        void onError(@NonNull Exception e);
    }

    public interface ReportDetailListener {
        void onReportUpdated(@Nullable DefectReport report);

        void onError(@NonNull Exception e);
    }

    public interface OperationCallback {
        void onSuccess();

        void onError(@NonNull Exception e);
    }

    public interface VerificationCallback {
        void onComplete(@NonNull VerificationResult result);

        void onError(@NonNull Exception e);
    }

    public static final class VerificationResult {
        private final boolean fixedConfirmed;
        private final boolean reopened;
        private final int notFixedCount;

        public VerificationResult(boolean fixedConfirmed, boolean reopened, int notFixedCount) {
            this.fixedConfirmed = fixedConfirmed;
            this.reopened = reopened;
            this.notFixedCount = notFixedCount;
        }

        public boolean isFixedConfirmed() {
            return fixedConfirmed;
        }

        public boolean isReopened() {
            return reopened;
        }

        public int getNotFixedCount() {
            return notFixedCount;
        }
    }

    private CaseTrackingRepository(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.offlineReportDao = AquaTriageDatabase.getInstance(appContext).offlineReportDao();
        this.ioExecutor = Executors.newFixedThreadPool(2);
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    @NonNull
    public static CaseTrackingRepository getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (CaseTrackingRepository.class) {
                if (instance == null) {
                    instance = new CaseTrackingRepository(context);
                }
            }
        }
        return instance;
    }

    @Nullable
    public String getCurrentUserUid() {
        if (!ensureFirebaseInitialized(appContext)) {
            return null;
        }
        try {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            return user != null ? user.getUid() : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Persists an unsent report locally into Room SQLite and schedules background WorkManager sync.
     * Intended for Module 1 offline fallback on network/server failure.
     */
    public void saveReportOffline(@NonNull OfflineReportEntity entity) {
        saveReportOffline(entity, null);
    }

    /**
     * Persists an unsent report locally into Room SQLite and schedules background WorkManager sync.
     */
    public void saveReportOffline(
            @NonNull OfflineReportEntity entity,
            @Nullable SaveOfflineCallback callback
    ) {
        ioExecutor.execute(() -> {
            try {
                long now = System.currentTimeMillis();
                if (entity.getCreatedAt() <= 0L) {
                    entity.setCreatedAt(now);
                }
                entity.setUpdatedAt(now);
                entity.setSyncState(OfflineReportEntity.SYNC_STATE_QUEUED);

                long localId = offlineReportDao.insert(entity);
                OfflineSyncScheduler.enqueueAutoSync(appContext);

                if (callback != null) {
                    mainHandler.post(() -> callback.onSaved(localId));
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    /**
     * Convenience method for Module 1 to save a failed/offline defect submission directly into Room.
     */
    public void saveReportOffline(
            @Nullable String reporterUid,
            @Nullable String locationLabel,
            @Nullable String faculty,
            @Nullable String building,
            @Nullable String room,
            @Nullable String faultCategory,
            @Nullable String flowClass,
            double estimatedLitresPerDay,
            @Nullable String receivingDepartment,
            @Nullable String description,
            @Nullable String doorSignLocalPath,
            @Nullable String faultVideoLocalPath,
            double latitude,
            double longitude,
            @Nullable SaveOfflineCallback callback
    ) {
        OfflineReportEntity entity = new OfflineReportEntity();
        entity.setReporterUid(reporterUid);
        entity.setLocationLabel(locationLabel);
        entity.setFaculty(faculty);
        entity.setBuilding(building);
        entity.setRoom(room);
        entity.setFaultCategory(faultCategory);
        entity.setFlowClass(flowClass);
        entity.setEstimatedLitresPerDay(estimatedLitresPerDay);
        entity.setReceivingDepartment(receivingDepartment);
        entity.setDescription(description);
        entity.setDoorSignLocalPath(doorSignLocalPath);
        entity.setFaultVideoLocalPath(faultVideoLocalPath);
        entity.setLatitude(latitude);
        entity.setLongitude(longitude);
        saveReportOffline(entity, callback);
    }

    @NonNull
    public LiveData<List<OfflineReportEntity>> observeOfflineReports() {
        return offlineReportDao.observeAllQueued();
    }

    public void retryOfflineReportNow(long localId) {
        OfflineSyncScheduler.enqueueImmediateSyncForReport(appContext, localId);
    }

    public void triggerAutoSync() {
        OfflineSyncScheduler.enqueueAutoSync(appContext);
    }

    /**
     * Observes all cloud-synced reports submitted by or subscribed to by {@code uid} in real time.
     */
    @NonNull
    public ListenerRegistration observeUserReports(
            @NonNull String uid,
            @NonNull ReportsListener listener
    ) {
        if (TextUtils.isEmpty(uid)) {
            mainHandler.post(() -> listener.onReportsUpdated(Collections.emptyList()));
            return () -> {
            };
        }
        FirebaseFirestore firestore = getFirestoreOrNull();
        if (firestore == null) {
            mainHandler.post(() -> listener.onReportsUpdated(Collections.emptyList()));
            return () -> {
            };
        }

        return firestore.collection(COLLECTION_REPORTS)
                .whereArrayContains("subscriberUids", uid)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        listener.onError(error);
                        return;
                    }
                    if (snapshots == null) {
                        listener.onReportsUpdated(Collections.emptyList());
                        return;
                    }
                    List<DefectReport> reports = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        DefectReport report = doc.toObject(DefectReport.class);
                        if (report != null) {
                            if (TextUtils.isEmpty(report.getReportId())) {
                                report.setReportId(doc.getId());
                            }
                            reports.add(report);
                        }
                    }
                    reports.sort((a, b) -> {
                        int updatedCmp = Long.compare(b.getUpdatedAt(), a.getUpdatedAt());
                        if (updatedCmp != 0) {
                            return updatedCmp;
                        }
                        return Long.compare(b.getCreatedAt(), a.getCreatedAt());
                    });
                    listener.onReportsUpdated(reports);
                });
    }

    /**
     * Observes a single defect report document in real time.
     */
    @NonNull
    public ListenerRegistration observeReportDetail(
            @NonNull String reportId,
            @NonNull ReportDetailListener listener
    ) {
        if (TextUtils.isEmpty(reportId)) {
            mainHandler.post(() -> listener.onError(new IllegalArgumentException("Missing reportId")));
            return () -> {
            };
        }
        FirebaseFirestore firestore = getFirestoreOrNull();
        if (firestore == null) {
            mainHandler.post(() -> listener.onError(
                    new IllegalStateException("Firebase is not initialized.")));
            return () -> {
            };
        }

        return firestore.collection(COLLECTION_REPORTS)
                .document(reportId)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        listener.onError(error);
                        return;
                    }
                    if (snapshot == null || !snapshot.exists()) {
                        listener.onReportUpdated(null);
                        return;
                    }
                    DefectReport report = snapshot.toObject(DefectReport.class);
                    if (report != null && TextUtils.isEmpty(report.getReportId())) {
                        report.setReportId(snapshot.getId());
                    }
                    listener.onReportUpdated(report);
                });
    }

    /**
     * Uploads an admin's after-repair photo Uri and marks the ticket as {@link TicketStatus#RESOLVED}.
     */
    public void uploadAfterPhotoAndResolveTicket(
            @NonNull String reportId,
            @NonNull Uri afterRepairPhotoUri,
            @Nullable OperationCallback callback
    ) {
        ioExecutor.execute(() -> {
            try {
                String uploadedUrl = MediaUploadManager.uploadUri(
                        appContext,
                        afterRepairPhotoUri,
                        "image/jpeg"
                );
                updateTicketStatusByAdmin(reportId, TicketStatus.RESOLVED, uploadedUrl, callback);
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    /**
     * Updates a ticket's lifecycle status as an Admin (Pending -> Verified -> In Progress -> Resolved).
     * Strictly rejects {@link TicketStatus#RESOLVED} when {@code afterRepairPhotoUrl} is empty.
     * When marked {@link TicketStatus#RESOLVED}, stores {@code afterRepairPhotoUrl} and resets
     * community verification counters ({@code notFixedVoterIds}, {@code notFixedCount = 0},
     * {@code fixedConfirmed = false}).
     */
    public void updateTicketStatusByAdmin(
            @NonNull String reportId,
            @NonNull TicketStatus newStatus,
            @Nullable String afterRepairPhotoUrl,
            @Nullable OperationCallback callback
    ) {
        if (TextUtils.isEmpty(reportId)) {
            postError(callback, new IllegalArgumentException("Report ID must not be empty."));
            return;
        }
        if (newStatus == TicketStatus.PENDING_SYNC) {
            postError(callback, new IllegalArgumentException("Cannot set cloud ticket status to PENDING_SYNC."));
            return;
        }
        if (newStatus == TicketStatus.RESOLVED && TextUtils.isEmpty(
                afterRepairPhotoUrl != null ? afterRepairPhotoUrl.trim() : null)) {
            postError(callback, new IllegalArgumentException(
                    "An after-repair photo is required to mark a ticket as Resolved."));
            return;
        }

        FirebaseFirestore firestore = getFirestoreOrNull();
        if (firestore == null) {
            postError(callback, new IllegalStateException("Firebase is not initialized."));
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", newStatus.getValue());
        updates.put("updatedAt", System.currentTimeMillis());

        if (newStatus == TicketStatus.RESOLVED) {
            updates.put("afterRepairPhotoUrl", afterRepairPhotoUrl.trim());
            updates.put("notFixedVoterIds", Collections.emptyList());
            updates.put("notFixedCount", 0);
            updates.put("fixedConfirmed", false);
        }

        firestore.collection(COLLECTION_REPORTS)
                .document(reportId)
                .update(updates)
                .addOnSuccessListener(unused -> {
                    if (callback != null) {
                        callback.onSuccess();
                    }
                })
                .addOnFailureListener(e -> postError(callback, e));
    }

    /**
     * Executes an atomic Firestore Transaction for closed-loop community verification ("Is it fixed?") (FR-6).
     * Prevents duplicate "Not fixed" votes from the same {@code uid}, increments {@code notFixedCount},
     * appends {@code uid} to {@code notFixedVoterIds}, and automatically reopens the ticket when
     * {@code notFixedCount >= 2}.
     */
    public void submitCommunityVerification(
            @NonNull String reportId,
            @NonNull String uid,
            boolean isFixed,
            @Nullable VerificationCallback callback
    ) {
        if (TextUtils.isEmpty(reportId)) {
            postVerificationError(callback, new IllegalArgumentException("Missing reportId."));
            return;
        }
        if (TextUtils.isEmpty(uid)) {
            postVerificationError(callback, new IllegalArgumentException("User must be signed in to verify."));
            return;
        }

        FirebaseFirestore firestore = getFirestoreOrNull();
        if (firestore == null) {
            postVerificationError(callback, new IllegalStateException("Firebase is not initialized."));
            return;
        }

        DocumentReference reportRef = firestore.collection(COLLECTION_REPORTS).document(reportId);
        firestore.runTransaction(transaction -> {
                    DocumentSnapshot snapshot = transaction.get(reportRef);
                    if (!snapshot.exists()) {
                        throw new FirebaseFirestoreException(
                                "Report not found.",
                                FirebaseFirestoreException.Code.NOT_FOUND
                        );
                    }

                    DefectReport report = snapshot.toObject(DefectReport.class);
                    if (report == null) {
                        throw new FirebaseFirestoreException(
                                "Unable to parse report.",
                                FirebaseFirestoreException.Code.DATA_LOSS
                        );
                    }

                    if (report.getTicketStatus() != TicketStatus.RESOLVED) {
                        throw new FirebaseFirestoreException(
                                "Verification is only available when the ticket is Resolved.",
                                FirebaseFirestoreException.Code.FAILED_PRECONDITION
                        );
                    }

                    long now = System.currentTimeMillis();
                    if (isFixed) {
                        Map<String, Object> updates = new HashMap<>();
                        updates.put("fixedConfirmed", true);
                        updates.put("updatedAt", now);
                        transaction.update(reportRef, updates);
                        return new VerificationResult(true, false, report.getNotFixedCount());
                    }

                    List<String> voters = new ArrayList<>(report.getNotFixedVoterIds());
                    if (voters.contains(uid)) {
                        throw new FirebaseFirestoreException(
                                "You have already reported this issue as not fixed.",
                                FirebaseFirestoreException.Code.ALREADY_EXISTS
                        );
                    }

                    voters.add(uid);
                    int updatedNotFixedCount = report.getNotFixedCount() + 1;
                    boolean shouldReopen = updatedNotFixedCount >= REOPEN_VOTE_THRESHOLD;

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("notFixedVoterIds", voters);
                    updates.put("notFixedCount", updatedNotFixedCount);
                    updates.put("fixedConfirmed", false);
                    updates.put("updatedAt", now);
                    if (shouldReopen) {
                        updates.put("status", TicketStatus.REOPENED.getValue());
                    }

                    transaction.update(reportRef, updates);
                    return new VerificationResult(false, shouldReopen, updatedNotFixedCount);
                })
                .addOnSuccessListener(result -> {
                    if (callback != null) {
                        callback.onComplete(result);
                    }
                })
                .addOnFailureListener(e -> postVerificationError(callback, e));
    }

    @Nullable
    private FirebaseFirestore getFirestoreOrNull() {
        if (!ensureFirebaseInitialized(appContext)) {
            return null;
        }
        try {
            return FirebaseFirestore.getInstance();
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean ensureFirebaseInitialized(@NonNull Context context) {
        if (!FirebaseApp.getApps(context).isEmpty()) {
            return true;
        }
        try {
            return FirebaseApp.initializeApp(context) != null;
        } catch (Exception e) {
            return false;
        }
    }

    private void postError(@Nullable OperationCallback callback, @NonNull Exception e) {
        if (callback != null) {
            mainHandler.post(() -> callback.onError(e));
        }
    }

    private void postVerificationError(@Nullable VerificationCallback callback, @NonNull Exception e) {
        if (callback != null) {
            mainHandler.post(() -> callback.onError(e));
        }
    }
}
