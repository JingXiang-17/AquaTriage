package com.aquatriage.module3_tracking.data.repository;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageMetadata;

import com.aquatriage.General_Module.auth.FirestoreRoleStore;
import com.aquatriage.module4_gamification.AquaPointsStore;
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
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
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

    public enum MeTooOutcome {
        RECORDED,
        ALREADY_VOTED,
        OWN_REPORT,
        TICKET_CLOSED
    }

    public interface MeTooCallback {
        void onComplete(@NonNull MeTooOutcome outcome);

        void onError(@NonNull Exception error);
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

    /** Deletes a not-yet-synced offline report row (user withdraw before upload). */
    public void deleteOfflineReport(long localId, @Nullable OperationCallback callback) {
        ioExecutor.execute(() -> {
            try {
                offlineReportDao.deleteById(localId);
                if (callback != null) {
                    mainHandler.post(callback::onSuccess);
                }
            } catch (Exception e) {
                postError(callback, e);
            }
        });
    }

    /**
     * Hard-deletes a cloud report the user submitted (withdraw). The Firestore document,
     * its uploaded media, and the module 2 queue ticket are all removed, so admins no
     * longer see the report in any queue, dashboard, or stat.
     */
    public void withdrawReport(@NonNull DefectReport report, @Nullable OperationCallback callback) {
        FirebaseFirestore firestore = getFirestoreOrNull();
        if (firestore == null) {
            postError(callback, new IllegalStateException("Firebase is not available."));
            return;
        }
        String reportId = report.getReportId();
        // Queue ticket first so the admin queue never outlives the report
        com.aquatriage.module2_priority.TicketRepositoryProvider.get().removeByReportId(reportId);
        firestore.collection(COLLECTION_REPORTS).document(reportId).delete()
                .addOnSuccessListener(unused -> deleteWithdrawnMedia(report, callback))
                .addOnFailureListener(e -> postError(callback, e));
    }

    /** Best-effort Storage cleanup after the report doc is gone. */
    private void deleteWithdrawnMedia(@NonNull DefectReport report,
                                      @Nullable OperationCallback callback) {
        com.google.firebase.storage.FirebaseStorage storage =
                com.google.firebase.storage.FirebaseStorage.getInstance("gs://aquatriage.firebasestorage.app");
        java.util.List<com.google.android.gms.tasks.Task<?>> deletions = new ArrayList<>();
        deletions.add(deleteStorageFile(storage, report.getDoorSignPhotoUrl()));
        deletions.add(deleteStorageFile(storage, report.getFaultVideoUrl()));
        com.google.android.gms.tasks.Tasks.whenAll(deletions)
                .addOnSuccessListener(unused -> notifyWithdrawn(callback))
                .addOnFailureListener(e -> {
                    // Media cleanup is best-effort; the report itself is already gone
                    notifyWithdrawn(callback);
                });
    }

    @NonNull
    private static com.google.android.gms.tasks.Task<?> deleteStorageFile(
            @NonNull com.google.firebase.storage.FirebaseStorage storage,
            @Nullable String url) {
        if (TextUtils.isEmpty(url)) {
            return com.google.android.gms.tasks.Tasks.forResult(null);
        }
        return storage.getReferenceFromUrl(url).delete();
    }

    private void notifyWithdrawn(@Nullable OperationCallback callback) {
        if (callback != null) {
            mainHandler.post(callback::onSuccess);
        }
    }

    public void triggerAutoSync() {
        OfflineSyncScheduler.enqueueAutoSync(appContext);
    }

    /**
     * Observes only reports assigned to one admin department. The query intentionally
     * has one equality constraint; active/resolved splitting and priority sorting are client-side.
     */
    @NonNull
    public ListenerRegistration observeDepartmentReports(
            @Nullable String department,
            @NonNull ReportsListener listener
    ) {
        String trimmedDepartment = department == null ? "" : department.trim();
        if (trimmedDepartment.isEmpty()) {
            mainHandler.post(() -> listener.onError(
                    new IllegalArgumentException("Your admin account has no department assigned.")));
            return () -> { };
        }
        FirebaseFirestore firestore = getFirestoreOrNull();
        if (firestore == null) {
            mainHandler.post(() -> listener.onError(
                    new IllegalStateException("Firebase is not initialized.")));
            return () -> { };
        }
        return firestore.collection(COLLECTION_REPORTS)
                .whereEqualTo("receivingDepartment", trimmedDepartment)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        listener.onError(error);
                        return;
                    }
                    List<DefectReport> reports = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot document : snapshots.getDocuments()) {
                            DefectReport report = reportFromDocument(document);
                            android.util.Log.i("AquaTriage-Q", "doc " + document.getId()
                                    + " -> " + (report == null ? "PARSE FAILED"
                                    : report.getBuilding() + "/" + report.getStatus()));
                            if (report != null) reports.add(report);
                        }
                    }
                    android.util.Log.i("AquaTriage-Q",
                            "department listener delivering " + reports.size() + " reports");
                    listener.onReportsUpdated(reports);
                });
    }

    private static String safeString(@Nullable String value) {
        return value == null ? "" : value;
    }

    private static boolean isNextAdminStatus(@NonNull TicketStatus current,
                                             @NonNull TicketStatus next) {
        return (current == TicketStatus.PENDING && next == TicketStatus.VERIFIED)
                || (current == TicketStatus.VERIFIED && next == TicketStatus.IN_PROGRESS)
                || (current == TicketStatus.IN_PROGRESS && next == TicketStatus.RESOLVED)
                || (current == TicketStatus.REOPENED && next == TicketStatus.VERIFIED);
    }

    @Nullable
    private static DefectReport reportFromDocument(@NonNull DocumentSnapshot document) {
        if (!document.exists()) return null;
        try {
            DefectReport report = new DefectReport();
            report.setReportId(document.getId());
            report.setReporterUid(firstString(document, "reporterUid", "reporterId"));
            report.setReporterName(document.getString("reporterName"));
            report.setLocationLabel(document.getString("locationLabel"));
            report.setFaculty(document.getString("faculty"));
            report.setBuilding(document.getString("building"));
            report.setRoom(document.getString("room"));
            report.setFaultCategory(firstString(document, "faultCategory", "category"));
            report.setCategory(document.getString("category"));
            report.setFlowClass(document.getString("flowClass"));
            report.setEstimatedLitresPerDay(number(document, "estimatedLitresPerDay"));
            report.setReceivingDepartment(document.getString("receivingDepartment"));
            report.setDescription(document.getString("description"));
            report.setDoorSignPhotoUrl(document.getString("doorSignPhotoUrl"));
            report.setFaultVideoUrl(document.getString("faultVideoUrl"));
            report.setPhotoStoragePath(document.getString("photoStoragePath"));
            report.setVideoStoragePath(document.getString("videoStoragePath"));
            report.setAfterRepairPhotoUrl(document.getString("afterRepairPhotoUrl"));
            report.setAfterRepairPhotoStoragePath(document.getString("afterRepairPhotoStoragePath"));
            report.setStatus(document.getString("status"));
            report.setRejectionReason(document.getString("rejectionReason"));
            report.setMeTooCount((int) number(document, "meTooCount"));
            report.setMeTooVoterUids(stringList(document.get("meTooVoterUids")));
            report.setSubscriberUids(stringList(document.get("subscriberUids")));
            Object voters = document.get("notFixedVoterIds");
            if (voters == null) voters = document.get("notFixedVoters");
            report.setNotFixedVoterIds(stringList(voters));
            report.setNotFixedCount((int) number(document, "notFixedCount"));
            report.setFixedConfirmed(Boolean.TRUE.equals(document.getBoolean("fixedConfirmed")));
            report.setLatitude(number(document, "latitude"));
            report.setLongitude(number(document, "longitude"));
            report.setCreatedAt(timeMillis(document.get("createdAt")));
            report.setUpdatedAt(timeMillis(document.get("updatedAt")));
            report.setResolvedAt(timeMillis(document.get("resolvedAt")));
            return report;
        } catch (RuntimeException error) {
            android.util.Log.e("AquaTriage-Admin", "Unable to parse report " + document.getId(), error);
            return null;
        }
    }

    @Nullable
    private static String firstString(@NonNull DocumentSnapshot document, String first, String second) {
        String value = document.getString(first);
        return TextUtils.isEmpty(value) ? document.getString(second) : value;
    }

    private static double number(@NonNull DocumentSnapshot document, String field) {
        Object value = document.get(field);
        return value instanceof Number ? ((Number) value).doubleValue() : 0d;
    }

    @NonNull
    private static List<String> stringList(@Nullable Object value) {
        List<String> result = new ArrayList<>();
        if (value instanceof List<?>) {
            for (Object item : (List<?>) value) if (item instanceof String) result.add((String) item);
        }
        return result;
    }

    private static long timeMillis(@Nullable Object value) {
        if (value instanceof com.google.firebase.Timestamp) {
            return ((com.google.firebase.Timestamp) value).toDate().getTime();
        }
        if (value instanceof java.util.Date) return ((java.util.Date) value).getTime();
        if (value instanceof Number) return ((Number) value).longValue();
        return 0L;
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
                        DefectReport report = reportFromDocument(doc);
                        if (report != null) reports.add(report);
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
     * Observes every report in Firestore in real time — the cross-device source
     * of truth for the admin queue (no per-user filter).
     */
    @NonNull
    public ListenerRegistration observeAllReports(@NonNull ReportsListener listener) {
        FirebaseFirestore firestore = getFirestoreOrNull();
        if (firestore == null) {
            mainHandler.post(() -> listener.onError(
                    new IllegalStateException("Firebase is not initialized.")));
            return () -> {
            };
        }
        return firestore.collection(COLLECTION_REPORTS)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        listener.onError(error);
                        return;
                    }
                    List<DefectReport> reports = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            DefectReport report = reportFromDocument(doc);
                            // An admin-cleared rejected ticket disappears from the
                            // admin's Rejected queue (the student's view is unaffected)
                            if (report != null && !(report.getTicketStatus() == TicketStatus.REJECTED
                                    && report.isRejectedClearedByAdmin())) {
                                if (TextUtils.isEmpty(report.getReportId())) {
                                    report.setReportId(doc.getId());
                                }
                                reports.add(report);
                            }
                        }
                    }
                    reports.sort((a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                    listener.onReportsUpdated(reports);
                });
    }

    /** Admin approval: marks the report VERIFIED and clears any rejection reason. */
    public void approveReport(@NonNull String reportId, @Nullable OperationCallback callback) {
        updateStatusFields(reportId, callback, map -> {
            map.put("status", "VERIFIED");
            map.put("rejectionReason", null);
        });
    }

    /** Admin rejection: marks the report REJECTED with a mandatory reason. */
    public void rejectReport(@NonNull String reportId, @NonNull String reason,
                             @Nullable OperationCallback callback) {
        updateStatusFields(reportId, callback, map -> {
            map.put("status", "REJECTED");
            map.put("rejectionReason", reason);
        });
    }

    /** Generic status write (Pending / In Progress / Reopened / Resolved). */
    public void setReportStatus(@NonNull String reportId, @NonNull TicketStatus newStatus,
                                @Nullable OperationCallback callback) {
        updateStatusFields(reportId, callback, map -> map.put("status", newStatus.getValue()));
    }

    /**
     * "Clear" a rejected ticket: sets a per-side dismissed flag. Student clearing
     * hides it in the student's lists only; admin clearing hides it in the admin
     * Rejected queue only. The document stays for the other side.
     */
    public void clearRejectedTicket(@NonNull String reportId, boolean byAdmin,
                                    @Nullable OperationCallback callback) {
        updateStatusFields(reportId, callback, map ->
                map.put(byAdmin ? "rejectedClearedByAdmin" : "rejectedClearedByStudent", true));
    }

    private interface FieldMutator {
        void apply(@NonNull Map<String, Object> updates);
    }

    private void updateStatusFields(@NonNull String reportId, @Nullable OperationCallback callback,
                                    @NonNull FieldMutator mutator) {
        FirebaseFirestore firestore = getFirestoreOrNull();
        if (firestore == null) {
            postError(callback, new IllegalStateException("Firebase is not available."));
            return;
        }
        Map<String, Object> updates = new java.util.HashMap<>();
        mutator.apply(updates);
        updates.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        firestore.collection(COLLECTION_REPORTS).document(reportId).update(updates)
                .addOnSuccessListener(unused -> {
                    if (callback != null) {
                        mainHandler.post(callback::onSuccess);
                    }
                })
                .addOnFailureListener(e -> postError(callback, e));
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
                    DefectReport report = reportFromDocument(snapshot);
                    if (report != null) {
                        resolveMediaUrls(report, () -> listener.onReportUpdated(report));
                        return;
                    }
                    listener.onReportUpdated(report);
                });
    }

    /**
     * The submit flow stores opaque Storage paths (photoStoragePath /
     * videoStoragePath) but the detail screen displays download URLs. Resolve
     * the URLs once, off the Firestore callback thread, then deliver.
     */
    private void resolveMediaUrls(@NonNull DefectReport report, @NonNull Runnable done) {
        // Prefer explicit storage paths written at submit time
        String photoPath = report.getDoorSignPhotoPath();
        String videoPath = report.getFaultVideoStoragePath();
        java.util.concurrent.atomic.AtomicInteger remaining =
                new java.util.concurrent.atomic.AtomicInteger(0);
        Runnable step = () -> {
            if (remaining.decrementAndGet() == 0) {
                mainHandler.post(done);
            }
        };
        if (!TextUtils.isEmpty(photoPath)) {
            remaining.incrementAndGet();
            com.google.firebase.storage.FirebaseStorage.getInstance("gs://aquatriage.firebasestorage.app")
                    .getReference(photoPath)
                    .getDownloadUrl()
                    .addOnSuccessListener(url -> report.setDoorSignPhotoUrl(url.toString()))
                    .addOnFailureListener(e -> android.util.Log.w("AquaTriage-M3",
                            "Could not resolve photo URL for " + photoPath, e))
                    .addOnCompleteListener(t -> step.run());
        }
        if (!TextUtils.isEmpty(videoPath)) {
            remaining.incrementAndGet();
            com.google.firebase.storage.FirebaseStorage.getInstance("gs://aquatriage.firebasestorage.app")
                    .getReference(videoPath)
                    .getDownloadUrl()
                    .addOnSuccessListener(url -> report.setFaultVideoUrl(url.toString()))
                    .addOnFailureListener(e -> android.util.Log.w("AquaTriage-M3",
                            "Could not resolve video URL for " + videoPath, e))
                    .addOnCompleteListener(t -> step.run());
        }
        if (remaining.get() == 0) {
            mainHandler.post(done);
        }
    }

    /**
     * Uploads an admin's after-repair photo Uri and marks the ticket as {@link TicketStatus#RESOLVED}.
     */
    public void uploadAfterPhotoAndResolveTicket(
            @NonNull String reportId,
            @NonNull Uri afterRepairPhotoUri,
            @Nullable OperationCallback callback
    ) {
        uploadAfterPhoto(reportId, afterRepairPhotoUri, false, callback);
    }

    public void replaceResolvedAfterRepairPhoto(
            @NonNull String reportId,
            @NonNull Uri afterRepairPhotoUri,
            @Nullable OperationCallback callback
    ) {
        uploadAfterPhoto(reportId, afterRepairPhotoUri, true, callback);
    }

    private void uploadAfterPhoto(
            @NonNull String reportId,
            @NonNull Uri afterRepairPhotoUri,
            boolean replacingResolvedPhoto,
            @Nullable OperationCallback callback
    ) {
        if (TextUtils.isEmpty(reportId)) {
            postError(callback, new IllegalArgumentException("Report ID must not be empty."));
            return;
        }
        ioExecutor.execute(() -> {
            File jpegFile = null;
            try {
                jpegFile = createDownsampledJpeg(afterRepairPhotoUri, reportId);
                String storagePath = "reports/" + reportId + "/after-repair/after.jpg";
                Uri localJpeg = Uri.fromFile(jpegFile);
                StorageMetadata metadata = new StorageMetadata.Builder()
                        .setContentType("image/jpeg")
                        .build();
                File uploadFile = jpegFile;
                FirebaseStorage.getInstance().getReference().child(storagePath)
                        .putFile(localJpeg, metadata)
                        .addOnSuccessListener(snapshot -> snapshot.getStorage().getDownloadUrl()
                                .addOnSuccessListener(downloadUrl ->
                                        updateTicketStatusByAdmin(reportId, TicketStatus.RESOLVED,
                                                downloadUrl.toString(), replacingResolvedPhoto, callback))
                                .addOnFailureListener(error -> postError(callback, error)))
                        .addOnFailureListener(error -> postError(callback, error))
                        .addOnCompleteListener(task -> {
                            if (uploadFile.exists() && !uploadFile.delete()) {
                                android.util.Log.w("AquaTriage-Admin",
                                        "Could not delete temporary after-photo " + uploadFile.getName());
                            }
                        });
            } catch (Exception error) {
                if (jpegFile != null && jpegFile.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    jpegFile.delete();
                }
                postError(callback, error);
            }
        });
    }

    @NonNull
    private File createDownsampledJpeg(@NonNull Uri source, @NonNull String reportId) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = appContext.getContentResolver().openInputStream(source)) {
            if (input == null) throw new IOException("Could not open the selected after photo.");
            BitmapFactory.decodeStream(input, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("The selected file is not a readable image.");
        }
        int sample = 1;
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        Bitmap bitmap;
        try (InputStream input = appContext.getContentResolver().openInputStream(source)) {
            if (input == null) throw new IOException("Could not open the selected after photo.");
            bitmap = BitmapFactory.decodeStream(input, null, options);
        }
        if (bitmap == null) throw new IOException("The selected image could not be decoded.");
        File directory = new File(appContext.getCacheDir(), "admin_after_photos");
        if (!directory.exists() && !directory.mkdirs()) {
            bitmap.recycle();
            throw new IOException("Could not create the temporary after-photo folder.");
        }
        File output = new File(directory, reportId + "_after.jpg");
        try (FileOutputStream stream = new FileOutputStream(output)) {
            boolean compressed = bitmap.compress(Bitmap.CompressFormat.JPEG, 82, stream);
            stream.flush();
            if (!compressed) throw new IOException("Could not encode the after photo as JPEG.");
        } finally {
            bitmap.recycle();
        }
        if (output.length() <= 0 || output.length() > 8L * 1024L * 1024L) {
            // Re-encode at lower quality before rejecting a very large image.
            Bitmap retryBitmap = BitmapFactory.decodeFile(output.getAbsolutePath());
            if (retryBitmap == null) throw new IOException("The after photo could not be compressed.");
            try (FileOutputStream stream = new FileOutputStream(output)) {
                if (!retryBitmap.compress(Bitmap.CompressFormat.JPEG, 60, stream)) {
                    throw new IOException("Could not compress the after photo.");
                }
            } finally {
                retryBitmap.recycle();
            }
        }
        if (output.length() <= 0 || output.length() > 8L * 1024L * 1024L) {
            throw new IOException("The compressed after photo is still too large.");
        }
        return output;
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
        updateTicketStatusByAdmin(reportId, newStatus, afterRepairPhotoUrl, false, callback);
    }

    private void updateTicketStatusByAdmin(
            @NonNull String reportId,
            @NonNull TicketStatus newStatus,
            @Nullable String afterRepairPhotoUrl,
            boolean replacingResolvedPhoto,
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

        DocumentReference reportRef = firestore.collection(COLLECTION_REPORTS).document(reportId);
        FirebaseUser admin = FirebaseAuth.getInstance().getCurrentUser();
        if (admin == null || admin.isAnonymous()) {
            postError(callback, new IllegalStateException("Please sign in again as an admin."));
            return;
        }
        boolean seedAdmin = FirestoreRoleStore.isSeedAdminEmail(admin.getEmail());
        DocumentReference userRef = firestore.collection("users").document(admin.getUid());
        firestore.runTransaction(transaction -> {
                    DocumentSnapshot userSnapshot = transaction.get(userRef);
                    DocumentSnapshot reportSnapshot = transaction.get(reportRef);
                    if (!seedAdmin && (!userSnapshot.exists() || !"admin".equalsIgnoreCase(
                            safeString(userSnapshot.getString("role"))))) {
                        throw new IllegalStateException("Only an admin can update ticket status.");
                    }
                    if (!reportSnapshot.exists()) {
                        throw new IllegalStateException("This report no longer exists.");
                    }
                    String adminDepartment = safeString(userSnapshot.getString("department")).trim();
                    String reportDepartment = safeString(reportSnapshot.getString("receivingDepartment")).trim();
                    if (!seedAdmin && (adminDepartment.isEmpty()
                            || !adminDepartment.equals(reportDepartment))) {
                        throw new IllegalStateException("This ticket is not assigned to your department.");
                    }
                    TicketStatus current = TicketStatus.fromValue(reportSnapshot.getString("status"));
                    boolean isPhotoReplacement = replacingResolvedPhoto
                            && current == TicketStatus.RESOLVED
                            && newStatus == TicketStatus.RESOLVED;
                    if (replacingResolvedPhoto && !isPhotoReplacement) {
                        throw new IllegalStateException(
                                "Only resolved tickets can have their repair photo replaced.");
                    }
                    if (!isPhotoReplacement && !isNextAdminStatus(current, newStatus)) {
                        throw new IllegalStateException("The ticket status changed. Refresh and try the next action.");
                    }
                    if (!isPhotoReplacement && newStatus == TicketStatus.VERIFIED
                            && current != TicketStatus.VERIFIED) {
                        String reporterUid = safeString(reportSnapshot.getString("reporterUid"));
                        if (reporterUid.isEmpty()) {
                            reporterUid = safeString(reportSnapshot.getString("reporterId"));
                        }
                        if (!reporterUid.isEmpty()) {
                            String reporterName = safeString(
                                    reportSnapshot.getString("reporterName")).trim();
                            if (reporterName.isEmpty()) reporterName = reporterUid;
                            String place = safeString(reportSnapshot.getString("building")).trim();
                            String room = safeString(reportSnapshot.getString("room")).trim();
                            if (!room.isEmpty()) {
                                place = place.isEmpty() ? room : place + " · " + room;
                            }
                            if (place.isEmpty()) {
                                place = safeString(reportSnapshot.getString("category")).trim();
                            }
                            if (place.isEmpty()) place = reportId;
                            AquaPointsStore.awardInTransaction(
                                    transaction, firestore, reporterUid, "report_" + reportId,
                                    AquaPointsStore.POINTS_PER_REPORT, "REPORT_VALIDATED",
                                    "Validated report: " + place, reporterName);
                        }
                    }
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("updatedAt", System.currentTimeMillis());
                    if (!isPhotoReplacement) {
                        updates.put("status", newStatus.getValue());
                    }
                    if (newStatus == TicketStatus.RESOLVED) {
                        updates.put("afterRepairPhotoUrl", afterRepairPhotoUrl.trim());
                        updates.put("afterRepairPhotoStoragePath",
                                "reports/" + reportId + "/after-repair/after.jpg");
                        if (!isPhotoReplacement) {
                            updates.put("resolvedAt",
                                    com.google.firebase.firestore.FieldValue.serverTimestamp());
                            updates.put("notFixedVoterIds", Collections.emptyList());
                            updates.put("notFixedVoters", Collections.emptyList());
                            updates.put("notFixedCount", 0);
                            updates.put("fixedConfirmed", false);
                        }
                    }
                    transaction.update(reportRef, updates);
                    return null;
                })
                .addOnSuccessListener(unused -> {
                    if (callback != null) callback.onSuccess();
                })
                .addOnFailureListener(error -> postError(callback, error));
    }

    /** Records a unique Me Too vote and awards the voter exactly once. */
    public void recordMeToo(@NonNull String reportId, @NonNull String uid,
                            @Nullable MeTooCallback callback) {
        if (TextUtils.isEmpty(reportId) || TextUtils.isEmpty(uid)) {
            postMeTooError(callback,
                    new IllegalArgumentException("Report ID and signed-in user are required."));
            return;
        }
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null || currentUser.isAnonymous()
                || !uid.equals(currentUser.getUid())) {
            postMeTooError(callback,
                    new IllegalStateException("Please sign in again to support this report."));
            return;
        }
        FirebaseFirestore firestore = getFirestoreOrNull();
        if (firestore == null) {
            postMeTooError(callback, new IllegalStateException("Firebase is not initialized."));
            return;
        }

        DocumentReference reportRef = firestore.collection(COLLECTION_REPORTS).document(reportId);
        String displayName = currentUser.getDisplayName();
        if (TextUtils.isEmpty(displayName)) displayName = uid;
        final String voterName = displayName;
        firestore.runTransaction(transaction -> {
                    DocumentSnapshot snapshot = transaction.get(reportRef);
                    if (!snapshot.exists()) {
                        throw new IllegalStateException("This report no longer exists.");
                    }
                    TicketStatus status = TicketStatus.fromValue(snapshot.getString("status"));
                    if (status == TicketStatus.RESOLVED || status == TicketStatus.REJECTED) {
                        return MeTooOutcome.TICKET_CLOSED;
                    }
                    String reporterUid = safeString(snapshot.getString("reporterUid"));
                    if (reporterUid.isEmpty()) {
                        reporterUid = safeString(snapshot.getString("reporterId"));
                    }
                    if (uid.equals(reporterUid)) {
                        return MeTooOutcome.OWN_REPORT;
                    }
                    List<String> voters = stringList(snapshot.get("meTooVoterUids"));
                    if (voters.contains(uid)) {
                        return MeTooOutcome.ALREADY_VOTED;
                    }
                    voters.add(uid);
                    List<String> subscribers = stringList(snapshot.get("subscriberUids"));
                    if (!subscribers.contains(uid)) subscribers.add(uid);
                    int meTooCount = (int) number(snapshot, "meTooCount") + 1;
                    String place = safeString(snapshot.getString("building")).trim();
                    String room = safeString(snapshot.getString("room")).trim();
                    if (!room.isEmpty()) place = place.isEmpty() ? room : place + " · " + room;
                    if (place.isEmpty()) {
                        place = safeString(snapshot.getString("category")).trim();
                    }
                    if (place.isEmpty()) place = reportId;

                    AquaPointsStore.awardInTransaction(
                            transaction, firestore, uid, "metoo_" + reportId,
                            AquaPointsStore.POINTS_PER_ME_TOO, "ME_TOO",
                            "Me Too support: " + place, voterName);
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("meTooVoterUids", voters);
                    updates.put("meTooCount", meTooCount);
                    updates.put("subscriberUids", subscribers);
                    updates.put("updatedAt", System.currentTimeMillis());
                    transaction.update(reportRef, updates);
                    return MeTooOutcome.RECORDED;
                })
                .addOnSuccessListener(outcome -> {
                    if (callback != null) callback.onComplete(outcome);
                })
                .addOnFailureListener(error -> postMeTooError(callback, error));
    }

    private void postMeTooError(@Nullable MeTooCallback callback, @NonNull Exception error) {
        if (callback != null) {
            mainHandler.post(() -> callback.onError(error));
        }
    }

    /** One unique reporter's Not Fixed vote; the second vote reopens the ticket atomically. */
    public void submitNotFixed(@NonNull String reportId, @NonNull String uid,
                               @Nullable VerificationCallback callback) {
        if (TextUtils.isEmpty(reportId) || TextUtils.isEmpty(uid)) {
            postVerificationError(callback, new IllegalArgumentException("Report ID and signed-in user are required."));
            return;
        }
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null || currentUser.isAnonymous() || !uid.equals(currentUser.getUid())) {
            postVerificationError(callback, new IllegalStateException("Please sign in again to verify this report."));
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
                        throw new IllegalStateException("This report no longer exists.");
                    }
                    TicketStatus status = TicketStatus.fromValue(snapshot.getString("status"));
                    if (status != TicketStatus.RESOLVED) {
                        throw new IllegalStateException("Not Fixed can only be submitted for a resolved report.");
                    }
                    Object rawVoters = snapshot.get("notFixedVoterIds");
                    if (rawVoters == null) rawVoters = snapshot.get("notFixedVoters");
                    List<String> voters = stringList(rawVoters);
                    if (voters.contains(uid)) {
                        throw new IllegalStateException("You have already submitted Not Fixed for this report.");
                    }
                    voters.add(uid);
                    int updatedCount = (int) number(snapshot, "notFixedCount") + 1;
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("notFixedVoterIds", voters);
                    updates.put("notFixedVoters", voters);
                    updates.put("notFixedCount", updatedCount);
                    updates.put("fixedConfirmed", false);
                    updates.put("updatedAt", System.currentTimeMillis());
                    boolean reopened = updatedCount >= REOPEN_VOTE_THRESHOLD;
                    if (reopened) updates.put("status", TicketStatus.REOPENED.getValue());
                    transaction.update(reportRef, updates);
                    return new VerificationResult(false, reopened, updatedCount);
                })
                .addOnSuccessListener(result -> {
                    if (callback != null) callback.onComplete(result);
                })
                .addOnFailureListener(error -> postVerificationError(callback, error));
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
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null || currentUser.isAnonymous()
                || !uid.equals(currentUser.getUid())) {
            postVerificationError(callback,
                    new IllegalStateException("Please sign in again to verify this report."));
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

                    DefectReport report = reportFromDocument(snapshot);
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
                        List<String> fixedVoters = stringList(snapshot.get("fixedVoterUids"));
                        if (!fixedVoters.contains(uid)) {
                            String displayName = currentUser.getDisplayName();
                            if (TextUtils.isEmpty(displayName)) displayName = uid;
                            AquaPointsStore.awardInTransaction(
                                    transaction, firestore, uid, "fixed_" + reportId,
                                    AquaPointsStore.POINTS_PER_FIXED_CONFIRMATION,
                                    "FIXED_CONFIRMATION",
                                    "Confirmed fixed: " + reportId, displayName);
                            fixedVoters.add(uid);
                        }
                        Map<String, Object> updates = new HashMap<>();
                        updates.put("fixedConfirmed", true);
                        updates.put("fixedVoterUids", fixedVoters);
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
                    updates.put("notFixedVoters", voters);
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
