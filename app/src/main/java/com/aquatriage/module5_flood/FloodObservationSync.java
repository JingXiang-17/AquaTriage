package com.aquatriage.module5_flood;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.aquatriage.General_Module.auth.FirebaseSession;
import com.aquatriage.General_Module.model.User;
import com.aquatriage.R;
import com.aquatriage.module4_gamification.AquaPointsStore;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Keeps locally cached flood observations and their shared Firestore source in sync. */
final class FloodObservationSync {
    private static final String TAG = "FloodObservationSync";
    private static final String COLLECTION = "floodObservations";
    private static final String NOTES_COLLECTION = "floodZoneNotes";
    private static final String PREFERENCES = "module5_flood_store_v3";
    private static final String PENDING_UPLOADS_KEY = "observation_uploads";
    private static final String PENDING_DELETES_KEY = "observation_deletes";
    private static final Set<String> DELETE_RETRIES_IN_FLIGHT =
            ConcurrentHashMap.newKeySet();

    interface ErrorListener {
        void onError(@NonNull Exception error);
    }

    private final Context context;
    private final SharedPreferences preferences;
    private final FloodStore store;
    private final Set<String> pointAwardsInFlight = new HashSet<>();
    @Nullable private ListenerRegistration registration;
    @Nullable private ListenerRegistration notesRegistration;
    @Nullable private Runnable onChanged;
    @Nullable private ErrorListener onError;

    FloodObservationSync(@NonNull Context context, @NonNull FloodStore store) {
        this.context = context.getApplicationContext();
        this.store = store;
        this.preferences = this.context.getSharedPreferences(
                PREFERENCES, Context.MODE_PRIVATE);
    }

    void start(@Nullable Runnable changed, @Nullable ErrorListener errorListener) {
        onChanged = changed;
        onError = errorListener;
        FirebaseSession.ensureSignedIn(context, this::startInternal);
    }

    private void startInternal() {
        String uid = FirebaseSession.currentUid();
        if (TextUtils.isEmpty(uid)) return;
        stop();
        try {
            registration = FirebaseFirestore.getInstance()
                    .collection(COLLECTION)
                    .addSnapshotListener((snapshot, error) -> {
                        if (error != null) {
                            reportError(error);
                            return;
                        }
                        if (snapshot == null) {
                            reportError(new IllegalStateException(
                                    "Flood observations returned no Firestore snapshot."));
                            return;
                        }
                        List<FloodObservation> remote;
                        try {
                            remote = readSnapshot(snapshot.getDocuments());
                        } catch (IllegalArgumentException invalidObservation) {
                            reportError(invalidObservation);
                            return;
                        }
                        applyRemoteSnapshot(uid, remote, !snapshot.getMetadata().isFromCache());
                    });

            notesRegistration = FirebaseFirestore.getInstance()
                    .collection(NOTES_COLLECTION)
                    .addSnapshotListener((snapshot, error) -> {
                        if (error != null || snapshot == null) return;
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            String zoneId = doc.getId();
                            String note = doc.getString("note");
                            store.updateAdminZoneNoteFromCloud(zoneId, note);
                        }
                        notifyChanged();
                    });
        } catch (RuntimeException error) {
            reportError(error);
        }
    }

    void stop() {
        if (registration != null) {
            registration.remove();
            registration = null;
        }
        if (notesRegistration != null) {
            notesRegistration.remove();
            notesRegistration = null;
        }
        onChanged = null;
        onError = null;
    }

    void saveAdminZoneNoteCloud(String zoneId, String note) {
        try {
            com.google.firebase.firestore.DocumentReference ref =
                    FirebaseFirestore.getInstance().collection(NOTES_COLLECTION).document(zoneId);
            if (note == null || note.trim().isEmpty()) {
                ref.delete().addOnFailureListener(this::reportError);
            } else {
                Map<String, Object> data = new HashMap<>();
                data.put("zoneId", zoneId);
                data.put("note", note.trim());
                data.put("updatedAt", System.currentTimeMillis());
                ref.set(data, SetOptions.merge()).addOnFailureListener(this::reportError);
            }
        } catch (Exception e) {
            reportError(e);
        }
    }

    void onLocalObservationsChanged(
            @NonNull List<FloodObservation> before,
            @NonNull List<FloodObservation> after) {
        String uid = FirebaseSession.currentUid();
        if (TextUtils.isEmpty(uid)) return;

        Map<String, FloodObservation> previousById = indexById(before);
        Map<String, FloodObservation> nextById = indexById(after);
        for (FloodObservation previous : before) {
            if (isSeed(previous) || nextById.containsKey(previous.id)) continue;
            if (!uid.equals(previous.reporterId)
                    || previous.status != FloodObservation.Status.PENDING) continue;
            addPending(PENDING_DELETES_KEY, previous.id);
            removePending(PENDING_UPLOADS_KEY, previous.id);
            FirebaseFirestore.getInstance().collection(COLLECTION)
                    .document(previous.id)
                    .delete()
                    .addOnSuccessListener(ignored -> removePending(
                            PENDING_DELETES_KEY, previous.id))
                    .addOnFailureListener(error -> {
                        removePending(PENDING_DELETES_KEY, previous.id);
                        restoreRemoteObservation(previous.id);
                        reportError(error);
                    });
        }

        for (FloodObservation current : after) {
            if (isSeed(current)) continue;
            FloodObservation previous = previousById.get(current.id);
            if (previous != null && sameObservation(previous, current)) continue;
            if (previous == null && !uid.equals(current.reporterId)) continue;
            if (previous != null && !uid.equals(current.reporterId)
                    && !isLocallyAdmin()) continue;
            if (previous == null) {
                writeObservation(current);
            } else if (current.status == FloodObservation.Status.CONFIRMED) {
                addPending(PENDING_UPLOADS_KEY, current.id);
                if (current.confirmationSourceId != null) {
                    confirmNearbyObservation(current);
                } else if (isLocallyAdmin()) {
                    confirmAsAdmin(current);
                } else {
                    reportError(new IllegalStateException(
                            "A flood tag confirmation is missing its nearby report."));
                }
            }
        }
        notifyChanged();
    }

    private void applyRemoteSnapshot(String uid, List<FloodObservation> remote,
                                    boolean fromServer) {
        List<FloodObservation> previousLocal = store.getObservations();
        Map<String, FloodObservation> merged = new LinkedHashMap<>();
        Set<String> remoteIds = new HashSet<>();
        Set<String> pendingDeletes = readPending(PENDING_DELETES_KEY);
        for (FloodObservation observation : remote) {
            remoteIds.add(observation.id);
            if (!pendingDeletes.contains(observation.id)) {
                merged.put(observation.id, observation);
            }
        }
        for (FloodObservation observation : previousLocal) {
            if (isSeed(observation)) {
                merged.put(observation.id, observation);
            }
        }

        boolean migrating = fromServer && !store.observationsMigratedToCloud();
        Set<String> pendingUploads = readPending(PENDING_UPLOADS_KEY);
        List<FloodObservation> legacyUploads = new ArrayList<>();
        for (FloodObservation observation : previousLocal) {
            if (pendingDeletes.contains(observation.id) || isSeed(observation)) continue;
            boolean uploadPending = pendingUploads.contains(observation.id);
            if (remoteIds.contains(observation.id) && !uploadPending) continue;
            boolean reporterOwnsObservation = uid.equals(observation.reporterId);
            if (migrating && reporterOwnsObservation) {
                merged.put(observation.id, observation);
                legacyUploads.add(observation);
            } else if (!fromServer && reporterOwnsObservation
                    || pendingUploads.contains(observation.id)) {
                merged.put(observation.id, observation);
            }
        }
        store.replaceCloudObservations(new ArrayList<>(merged.values()));

        if (fromServer) {
            if (!migrating) {
                retryPendingUploads();
                retryPendingDeletes(uid);
            }
            List<FloodObservation> current = store.getObservations();
            List<FloodObservation> confirmed = FloodObservation.confirmNearby(current);
            if (hasChanges(current, confirmed)) {
                store.saveObservations(confirmed);
            }
            if (migrating) {
                Map<String, FloodObservation> currentById =
                        indexById(store.getObservations());
                List<FloodObservation> observationsToMigrate = new ArrayList<>();
                for (FloodObservation observation : legacyUploads) {
                    FloodObservation latest = currentById.get(observation.id);
                    if (latest != null) observationsToMigrate.add(latest);
                }
                migrateLegacyObservations(observationsToMigrate);
            }
            awardConfirmedRemoteObservations(uid, remote);
        }
        notifyChanged();
    }

    private void migrateLegacyObservations(List<FloodObservation> observations) {
        List<Task<Void>> uploads = new ArrayList<>();
        for (FloodObservation observation : observations) {
            addPending(PENDING_UPLOADS_KEY, observation.id);
            uploads.add(createLegacyObservation(observation));
        }
        if (uploads.isEmpty()) {
            markMigrationComplete();
            return;
        }
        Tasks.whenAll(uploads)
                .addOnSuccessListener(ignored -> {
                    for (FloodObservation observation : observations) {
                        removePending(PENDING_UPLOADS_KEY, observation.id);
                    }
                    markMigrationComplete();
                })
                .addOnFailureListener(this::reportError);
    }

    private Task<Void> createLegacyObservation(FloodObservation observation) {
        com.google.firebase.firestore.DocumentReference reference =
                FirebaseFirestore.getInstance().collection(COLLECTION)
                        .document(observation.id);
        return FirebaseFirestore.getInstance().runTransaction(transaction -> {
            if (transaction.get(reference).exists()) return false;
            transaction.set(reference, toData(observation));
            return true;
        }).continueWithTask(task -> {
            if (!task.isSuccessful()) {
                return Tasks.<Void>forException(task.getException());
            }
            removePending(PENDING_UPLOADS_KEY, observation.id);
            return Tasks.<Void>forResult(null);
        });
    }

    private void retryPendingUploads() {
        Set<String> pending = readPending(PENDING_UPLOADS_KEY);
        if (pending.isEmpty()) return;
        Map<String, FloodObservation> local = indexById(store.getObservations());
        for (String id : pending) {
            FloodObservation observation = local.get(id);
            if (observation == null) {
                removePending(PENDING_UPLOADS_KEY, id);
            } else {
                FirebaseFirestore.getInstance().collection(COLLECTION).document(id).get()
                        .addOnSuccessListener(snapshot -> retryObservation(observation, snapshot))
                        .addOnFailureListener(this::reportError);
            }
        }
    }

    private void retryObservation(FloodObservation local, DocumentSnapshot remoteSnapshot) {
        if (!remoteSnapshot.exists()) {
            writeObservation(local);
            return;
        }
        FloodObservation remote;
        try {
            remote = readObservation(remoteSnapshot);
        } catch (IllegalArgumentException invalidObservation) {
            reportError(invalidObservation);
            return;
        }
        if (sameObservation(local, remote)) {
            removePending(PENDING_UPLOADS_KEY, local.id);
        } else if (remote.isConfirmed()) {
            removePending(PENDING_UPLOADS_KEY, local.id);
            Map<String, FloodObservation> current = indexById(store.getObservations());
            current.put(remote.id, remote);
            store.replaceCloudObservations(new ArrayList<>(current.values()));
            notifyChanged();
        } else if (local.isConfirmed() && local.confirmationSourceId != null) {
            confirmNearbyObservation(local);
        } else if (local.isConfirmed() && isLocallyAdmin()) {
            confirmAsAdmin(local);
        } else {
            reportError(new IllegalStateException(
                    "A pending flood tag conflicts with its cloud record."));
        }
    }

    private void retryPendingDeletes(String uid) {
        for (String id : readPending(PENDING_DELETES_KEY)) {
            String retryKey = uid + ":" + id;
            if (!DELETE_RETRIES_IN_FLIGHT.add(retryKey)) continue;
            com.google.firebase.firestore.DocumentReference reference =
                    FirebaseFirestore.getInstance().collection(COLLECTION).document(id);
            reference.get()
                    .addOnSuccessListener(snapshot -> {
                        if (!snapshot.exists()) {
                            removePending(PENDING_DELETES_KEY, id);
                            DELETE_RETRIES_IN_FLIGHT.remove(retryKey);
                            return;
                        }
                        if (!mayDeletePendingObservation(uid,
                                snapshot.getString("reporterId"),
                                snapshot.getString("status"))) {
                            removePending(PENDING_DELETES_KEY, id);
                            restoreRemoteObservation(id);
                            DELETE_RETRIES_IN_FLIGHT.remove(retryKey);
                            return;
                        }
                        reference.delete()
                                .addOnSuccessListener(ignored -> {
                                    removePending(PENDING_DELETES_KEY, id);
                                    DELETE_RETRIES_IN_FLIGHT.remove(retryKey);
                                })
                                .addOnFailureListener(error -> {
                                    DELETE_RETRIES_IN_FLIGHT.remove(retryKey);
                                    if (isPermissionDenied(error)) {
                                        removePending(PENDING_DELETES_KEY, id);
                                        restoreRemoteObservation(id);
                                    }
                                    reportError(error);
                                });
                    })
                    .addOnFailureListener(error -> {
                        DELETE_RETRIES_IN_FLIGHT.remove(retryKey);
                        reportError(error);
                    });
        }
    }

    static boolean mayDeletePendingObservation(
            String uid, String reporterId, String status) {
        return uid != null && !uid.isEmpty()
                && uid.equals(reporterId)
                && FloodObservation.Status.PENDING.name().equals(status);
    }

    private static boolean isPermissionDenied(Exception error) {
        return error instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) error).getCode()
                == FirebaseFirestoreException.Code.PERMISSION_DENIED;
    }

    private void writeObservation(FloodObservation observation) {
        addPending(PENDING_UPLOADS_KEY, observation.id);
        Task<Void> write = FirebaseFirestore.getInstance().collection(COLLECTION)
                .document(observation.id)
                .set(toData(observation), SetOptions.merge());
        write.addOnSuccessListener(ignored -> removePending(
                PENDING_UPLOADS_KEY, observation.id));
        write.addOnFailureListener(error -> reportError(error));
    }

    private void confirmNearbyObservation(FloodObservation observation) {
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        com.google.firebase.firestore.DocumentReference target = firestore
                .collection(COLLECTION).document(observation.id);
        com.google.firebase.firestore.DocumentReference source = firestore
                .collection(COLLECTION).document(observation.confirmationSourceId);
        firestore.runTransaction(transaction -> {
            DocumentSnapshot targetSnapshot = transaction.get(target);
            DocumentSnapshot sourceSnapshot = transaction.get(source);
            if (!targetSnapshot.exists()
                    || "CONFIRMED".equals(targetSnapshot.getString("status"))) {
                return false;
            }
            String targetReporter = targetSnapshot.getString("reporterId");
            String sourceReporter = sourceSnapshot.getString("reporterId");
            if (!sourceSnapshot.exists() || TextUtils.isEmpty(targetReporter)
                    || TextUtils.isEmpty(sourceReporter)
                    || targetReporter.equals(sourceReporter)
                    || number(targetSnapshot, "latitude") != observation.latitude
                    || number(targetSnapshot, "longitude") != observation.longitude
                    || FloodRiskCalculator.distanceMeters(
                        observation.latitude, observation.longitude,
                        number(sourceSnapshot, "latitude"),
                        number(sourceSnapshot, "longitude"))
                        > FloodObservation.CONFIRM_RADIUS_METERS) {
                throw new IllegalStateException(
                        "Nearby flood reports do not meet the confirmation requirements.");
            }
            Map<String, Object> updates = new HashMap<>();
            updates.put("status", FloodObservation.Status.CONFIRMED.name());
            updates.put("confirmations", observation.confirmations);
            updates.put("pointsCredited", FloodObservation.POINTS_PER_TAG);
            updates.put("confirmationSourceId", source.getId());
            transaction.update(target, updates);
            return true;
        }).addOnSuccessListener(ignored ->
                removePending(PENDING_UPLOADS_KEY, observation.id))
                .addOnFailureListener(this::reportError);
    }

    private void confirmAsAdmin(FloodObservation observation) {
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        com.google.firebase.firestore.DocumentReference target = firestore
                .collection(COLLECTION).document(observation.id);
        firestore.runTransaction(transaction -> {
            DocumentSnapshot snapshot = transaction.get(target);
            if (!snapshot.exists()
                    || "CONFIRMED".equals(snapshot.getString("status"))) {
                return false;
            }
            Map<String, Object> updates = new HashMap<>();
            updates.put("status", FloodObservation.Status.CONFIRMED.name());
            updates.put("confirmations", observation.confirmations);
            updates.put("pointsCredited", FloodObservation.POINTS_PER_TAG);
            transaction.update(target, updates);
            return true;
        }).addOnSuccessListener(ignored ->
                removePending(PENDING_UPLOADS_KEY, observation.id))
                .addOnFailureListener(this::reportError);
    }

    private void awardConfirmedRemoteObservations(
            String uid, List<FloodObservation> remoteObservations) {
        User user = com.aquatriage.General_Module.CoreApp.auth() == null
                ? null : com.aquatriage.General_Module.CoreApp.auth().getCurrentUser();
        String displayName = user == null ? null : user.getFullName();
        for (FloodObservation observation : remoteObservations) {
            if (!uid.equals(observation.reporterId) || !observation.isConfirmed()
                    || isSeed(observation) || !pointAwardsInFlight.add(observation.id)) {
                continue;
            }
            String description = context.getString(R.string.rewards_log_flood_tag,
                    observation.tag.replace('_', ' ').toLowerCase(java.util.Locale.ROOT));
            AquaPointsStore.award(uid, "flood_" + observation.id,
                    FloodObservation.POINTS_PER_TAG, "FLOOD_TAG", description,
                    displayName, error -> {
                        if (error != null) {
                            pointAwardsInFlight.remove(observation.id);
                            reportError(error);
                        }
                    });
        }
    }

    private void restoreRemoteObservation(String id) {
        FirebaseFirestore.getInstance().collection(COLLECTION).document(id).get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) return;
                    try {
                        FloodObservation observation = readObservation(snapshot);
                        List<FloodObservation> all = store.getObservations();
                        Map<String, FloodObservation> indexed = indexById(all);
                        indexed.put(id, observation);
                        store.replaceCloudObservations(new ArrayList<>(indexed.values()));
                        notifyChanged();
                    } catch (IllegalArgumentException invalidObservation) {
                        reportError(invalidObservation);
                    }
                })
                .addOnFailureListener(this::reportError);
    }

    private void markMigrationComplete() {
        try {
            store.markObservationsMigratedToCloud();
        } catch (RuntimeException error) {
            reportError(error);
        }
    }

    private static List<FloodObservation> readSnapshot(
            List<DocumentSnapshot> documents) {
        List<FloodObservation> observations = new ArrayList<>();
        for (DocumentSnapshot document : documents) {
            observations.add(readObservation(document));
        }
        return observations;
    }

    private static FloodObservation readObservation(DocumentSnapshot document) {
        String id = document.getString("id");
        String zoneId = document.getString("zoneId");
        String tag = document.getString("tag");
        String status = document.getString("status");
        Object latitude = document.get("latitude");
        Object longitude = document.get("longitude");
        Object createdAt = document.get("createdAt");
        if (id == null || zoneId == null || tag == null
                || !(latitude instanceof Number) || !(longitude instanceof Number)
                || !(createdAt instanceof Number) || status == null) {
            throw new IllegalArgumentException(
                    "A synced flood observation is missing required fields.");
        }
        try {
            return new FloodObservation(id, zoneId, tag,
                    ((Number) latitude).doubleValue(),
                    ((Number) longitude).doubleValue(),
                    ((Number) createdAt).longValue(),
                    number(document, "reporterDistanceMeters"),
                    document.getString("reporterId"),
                    document.getString("reporterName"),
                    (int) number(document, "confirmations"),
                    FloodObservation.Status.valueOf(status),
                    (int) number(document, "pointsCredited"),
                    document.getString("confirmationSourceId"));
        } catch (IllegalArgumentException invalidObservation) {
            throw new IllegalArgumentException(
                    "A synced flood observation contains invalid values.", invalidObservation);
        }
    }

    private static Map<String, Object> toData(FloodObservation observation) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", observation.id);
        data.put("zoneId", observation.zoneId);
        data.put("tag", observation.tag);
        data.put("latitude", observation.latitude);
        data.put("longitude", observation.longitude);
        data.put("createdAt", observation.createdAt);
        data.put("reporterDistanceMeters", observation.reporterDistanceMeters);
        if (observation.reporterId != null) {
            data.put("reporterId", observation.reporterId);
        }
        if (observation.reporterName != null) {
            data.put("reporterName", observation.reporterName);
        }
        data.put("confirmations", observation.confirmations);
        data.put("status", observation.status.name());
        data.put("pointsCredited", observation.pointsCredited);
        if (observation.confirmationSourceId != null) {
            data.put("confirmationSourceId", observation.confirmationSourceId);
        }
        return data;
    }

    private static double number(DocumentSnapshot document, String field) {
        Object value = document.get(field);
        return value instanceof Number ? ((Number) value).doubleValue() : 0d;
    }

    private static boolean hasChanges(List<FloodObservation> before,
                                      List<FloodObservation> after) {
        Map<String, FloodObservation> old = indexById(before);
        Map<String, FloodObservation> updated = indexById(after);
        if (!old.keySet().equals(updated.keySet())) return true;
        for (String id : old.keySet()) {
            if (!sameObservation(old.get(id), updated.get(id))) return true;
        }
        return false;
    }

    private static boolean sameObservation(FloodObservation left, FloodObservation right) {
        return left.id.equals(right.id)
                && left.zoneId.equals(right.zoneId)
                && left.tag.equals(right.tag)
                && Double.compare(left.latitude, right.latitude) == 0
                && Double.compare(left.longitude, right.longitude) == 0
                && left.createdAt == right.createdAt
                && Double.compare(left.reporterDistanceMeters,
                    right.reporterDistanceMeters) == 0
                && java.util.Objects.equals(left.reporterId, right.reporterId)
                && java.util.Objects.equals(left.reporterName, right.reporterName)
                && left.confirmations == right.confirmations
                && left.status == right.status
                && left.pointsCredited == right.pointsCredited
                && java.util.Objects.equals(
                    left.confirmationSourceId, right.confirmationSourceId);
    }

    private static Map<String, FloodObservation> indexById(
            List<FloodObservation> observations) {
        Map<String, FloodObservation> indexed = new LinkedHashMap<>();
        for (FloodObservation observation : observations) {
            indexed.put(observation.id, observation);
        }
        return indexed;
    }

    private static boolean isSeed(FloodObservation observation) {
        return observation.id.startsWith("seed-obs-");
    }

    private boolean isLocallyAdmin() {
        User user = com.aquatriage.General_Module.CoreApp.auth() == null
                ? null : com.aquatriage.General_Module.CoreApp.auth().getCurrentUser();
        return user != null && user.isAdmin();
    }

    private void notifyChanged() {
        if (onChanged != null) onChanged.run();
    }

    private void reportError(Exception error) {
        Log.e(TAG, "Failed to synchronize flood observations.", error);
        if (onError != null) onError.onError(error);
    }

    private Set<String> readPending(String key) {
        Set<String> saved = preferences.getStringSet(key, Collections.emptySet());
        return saved == null ? new HashSet<>() : new HashSet<>(saved);
    }

    private void addPending(String key, String id) {
        Set<String> values = readPending(key);
        if (values.add(id)) {
            preferences.edit().putStringSet(key, values).apply();
        }
    }

    private void removePending(String key, String id) {
        Set<String> values = readPending(key);
        if (values.remove(id)) {
            preferences.edit().putStringSet(key, values).apply();
        }
    }
}
