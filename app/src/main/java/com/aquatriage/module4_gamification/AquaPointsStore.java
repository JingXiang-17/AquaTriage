package com.aquatriage.module4_gamification;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.aquatriage.General_Module.model.User;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.Transaction;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Shared, idempotent point account and transaction log. */
public final class AquaPointsStore {

    public static final int POINTS_PER_ME_TOO = 5;
    public static final int POINTS_PER_FIXED_CONFIRMATION = 5;
    public static final int POINTS_PER_REPORT = ReportPoints.POINTS_PER_REPORT;
    private static final int ACCOUNT_VERSION = 2;
    private static final int LEGACY_BATCH_SIZE = 400;
    private static final String WELCOME_EVENT_ID = "welcome_bonus";
    private static final String EVENT_COLLECTION = "transactions";

    private AquaPointsStore() {
    }

    public interface TransactionsListener {
        void onTransactionsUpdated(@NonNull List<PointsTransaction> transactions);
        void onError(@NonNull Exception error);
    }

    public static ListenerRegistration observeTransactions(
            @NonNull String userId, @NonNull TransactionsListener listener) {
        return FirebaseFirestore.getInstance()
                .collection(GamificationLeaderboardStore.COLLECTION)
                .document(userId)
                .collection(EVENT_COLLECTION)
                .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        listener.onError(error);
                        return;
                    }
                    if (snapshot == null) {
                        listener.onError(new IllegalStateException(
                                "The AquaPoints transaction log returned no snapshot."));
                        return;
                    }
                    try {
                        List<PointsTransaction> result = new ArrayList<>();
                        for (DocumentSnapshot document : snapshot.getDocuments()) {
                            result.add(readTransaction(document));
                        }
                        listener.onTransactionsUpdated(result);
                    } catch (IllegalArgumentException invalidTransaction) {
                        listener.onError(invalidTransaction);
                    }
                });
    }

    /**
     * Migrates the old local balance once, then creates a one-time welcome award if needed.
     */
    public static void initializeAccount(
            @NonNull User user,
            @NonNull List<PointsTransaction> legacyTransactions,
            @NonNull List<String> legacyBadges,
            boolean legacyWelcomeIncluded,
            @NonNull Consumer<Exception> callback) {
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        String accountUid = resolveAccountUid(user,
                firebaseUser == null ? null : firebaseUser.getUid(),
                firebaseUser == null ? null : firebaseUser.getEmail(),
                firebaseUser == null || firebaseUser.isAnonymous());
        if (accountUid == null) {
            callback.accept(new IllegalStateException(
                    "Please sign in again with the account associated with your AquaPoints profile."));
            return;
        }
        String displayName = displayName(user);
        if (displayName.isEmpty()) {
            callback.accept(new IllegalArgumentException(
                    "A display name is required to initialize AquaPoints."));
            return;
        }

        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        DocumentReference account = accountReference(firestore, accountUid);
        DocumentReference welcomeEvent = eventReference(account, WELCOME_EVENT_ID);
        int legacyBalance = PointsCalculator.creditedBalance(legacyTransactions);
        int legacyEarned = PointsCalculator.earnedTotal(legacyTransactions);
        int legacyFloodAwards = creditedFloodAwards(legacyTransactions);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot existing = transaction.get(account);
            DocumentSnapshot savedWelcome = transaction.get(welcomeEvent);
            int version = integer(existing, "accountVersion", 0);
            boolean needsMigration = !existing.exists() || version < ACCOUNT_VERSION;
            boolean claimed = existing.exists()
                    && Boolean.TRUE.equals(existing.getBoolean("welcomeBonusClaimed"));
            boolean welcomeExists = savedWelcome.exists();
            int points;
            int balance;
            List<String> badges;
            boolean migrateEvents;

            if (needsMigration) {
                int pointsBeforeMigration = integer(existing, "points", 0);
                int legacyPointsBase = integer(
                        existing, "legacyPointsBase", pointsBeforeMigration);
                int unmergedAwards = integer(existing, "preMigrationAwards", 0);
                int unmergedFloodAwards = Math.max(0,
                        integer(existing, "preMigrationFloodAwards", 0) - legacyFloodAwards);
                unmergedAwards = Math.addExact(unmergedAwards, unmergedFloodAwards);
                points = Math.addExact(
                        Math.max(legacyPointsBase, legacyEarned), unmergedAwards);
                balance = Math.addExact(legacyBalance, unmergedAwards);
                badges = mergedBadges(existing, legacyBadges);
                claimed = claimed || legacyWelcomeIncluded || welcomeExists;
                migrateEvents = !Boolean.TRUE.equals(
                        existing.getBoolean("legacyEventsMigrated"));
            } else {
                points = integer(existing, "points", 0);
                balance = integer(existing, "balance", 0);
                badges = readBadges(existing);
                migrateEvents = !Boolean.TRUE.equals(
                        existing.getBoolean("legacyEventsMigrated"));
            }

            if (!welcomeExists && !claimed) {
                points = Math.addExact(points, ReportPoints.WELCOME_BONUS);
                balance = Math.addExact(balance, ReportPoints.WELCOME_BONUS);
                claimed = true;
                transaction.set(welcomeEvent, eventData(
                        "WELCOME", "Welcome bonus", ReportPoints.WELCOME_BONUS,
                        "welcome_bonus", null));
            } else if (!welcomeExists && claimed) {
                transaction.set(welcomeEvent, eventData(
                        "WELCOME", "Welcome bonus", ReportPoints.WELCOME_BONUS,
                        "welcome_bonus", null));
            } else {
                claimed = true;
            }

            Map<String, Object> data = accountData(displayName, points, balance, badges,
                    claimed, ACCOUNT_VERSION, !migrateEvents);
            data.put("legacyPointsBase", Math.max(
                    integer(existing, "legacyPointsBase", integer(existing, "points", 0)),
                    legacyEarned));
            transaction.set(account, data, SetOptions.merge());
            return migrateEvents;
        }).addOnSuccessListener(migrateEvents -> {
            if (migrateEvents) {
                writeLegacyEvents(firestore, account, legacyTransactions, callback);
            } else {
                callback.accept(null);
            }
        }).addOnFailureListener(callback::accept);
    }

    public static void award(
            @NonNull String userId, @NonNull String eventId, int amount,
            @NonNull String eventType, @NonNull String description,
            @Nullable String displayName, @NonNull Consumer<Exception> callback) {
        if (amount <= 0) {
            callback.accept(new IllegalArgumentException(
                    "A point award must be a positive amount."));
            return;
        }
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        firestore.runTransaction(transaction -> awardInTransaction(
                transaction, firestore, userId, eventId, amount, eventType,
                description, displayName))
                .addOnSuccessListener(ignored -> callback.accept(null))
                .addOnFailureListener(callback::accept);
    }

    /**
     * Applies an award in the caller's transaction so the source event and points cannot diverge.
     * Must be called before the transaction performs any writes.
     */
    public static boolean awardInTransaction(
            @NonNull Transaction transaction, @NonNull FirebaseFirestore firestore,
            @NonNull String userId, @NonNull String eventId, int amount,
            @NonNull String eventType, @NonNull String description,
            @Nullable String displayName) throws com.google.firebase.firestore.FirebaseFirestoreException {
        validateEvent(eventId, eventType, amount, description);
        DocumentReference account = accountReference(firestore, userId);
        DocumentReference event = eventReference(account, eventId);
        DocumentSnapshot savedEvent = transaction.get(event);
        DocumentSnapshot savedAccount = transaction.get(account);
        if (savedEvent.exists()) {
            if (integer(savedEvent, "amount", Integer.MIN_VALUE) != amount
                    || !eventType.equals(savedEvent.getString("eventType"))) {
                throw new IllegalArgumentException(
                        "AquaPoints event ID was reused with different award data.");
            }
            return false;
        }

        String resolvedName = usable(displayName)
                ? displayName.trim() : savedAccount.getString("displayName");
        if (!usable(resolvedName)) {
            throw new IllegalArgumentException(
                    "A display name is required before awarding AquaPoints.");
        }
        int points = Math.addExact(integer(savedAccount, "points", 0), amount);
        int balance = Math.addExact(integer(savedAccount, "balance", 0), amount);
        List<String> badges = readBadges(savedAccount);
        boolean claimed = Boolean.TRUE.equals(savedAccount.getBoolean("welcomeBonusClaimed"));
        int version = integer(savedAccount, "accountVersion", 0);
        boolean legacyEventsMigrated = Boolean.TRUE.equals(
                savedAccount.getBoolean("legacyEventsMigrated"));

        Map<String, Object> accountData = accountData(resolvedName, points, balance, badges,
                claimed, version, legacyEventsMigrated);
        accountData.put("lastEventId", eventId);
        if (version < ACCOUNT_VERSION) {
            accountData.put("legacyPointsBase",
                    integer(savedAccount, "legacyPointsBase", integer(savedAccount, "points", 0)));
            int unmergedAwards = integer(savedAccount, "preMigrationAwards", 0);
            if ("ME_TOO".equals(eventType) || "FIXED_CONFIRMATION".equals(eventType)) {
                accountData.put("preMigrationAwards", Math.addExact(unmergedAwards, amount));
            } else if ("FLOOD_TAG".equals(eventType)) {
                accountData.put("preMigrationFloodAwards", Math.addExact(
                        integer(savedAccount, "preMigrationFloodAwards", 0), amount));
            }
        }
        Map<String, Object> eventData = eventData(eventType, description, amount, eventId, null);
        String sourcePrefix = sourcePrefix(eventType);
        if (sourcePrefix != null) {
            eventData.put("sourceId", eventId.substring(sourcePrefix.length()));
        }
        transaction.set(account, accountData, SetOptions.merge());
        transaction.set(event, eventData, SetOptions.merge());
        return true;
    }

    public static void unlockTitle(
            @NonNull String userId, @NonNull String rewardId, int cost,
            @NonNull String title, @NonNull Consumer<Exception> callback) {
        if (cost <= 0 || !usable(rewardId) || !usable(title)) {
            callback.accept(new IllegalArgumentException("Invalid title redemption."));
            return;
        }
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null || currentUser.isAnonymous()
                || !userId.equals(currentUser.getUid())) {
            callback.accept(new IllegalStateException(
                    "Please sign in again before redeeming an AquaPoints title."));
            return;
        }
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        DocumentReference account = accountReference(firestore, userId);
        String eventId = "title_" + rewardId;
        DocumentReference event = eventReference(account, eventId);
        firestore.runTransaction(transaction -> {
            DocumentSnapshot savedEvent = transaction.get(event);
            DocumentSnapshot savedAccount = transaction.get(account);
            if (savedEvent.exists()) {
                return false;
            }
            if (!savedAccount.exists()) {
                throw new IllegalStateException(
                        "Your AquaPoints account is not ready. Please try again.");
            }
            List<String> badges = readBadges(savedAccount);
            if (badges.contains(title)) {
                return false;
            }
            int balance = integer(savedAccount, "balance", 0);
            if (balance < cost) {
                throw new IllegalStateException(
                        "You do not have enough AquaPoints for this title.");
            }
            badges.add(title);
            transaction.set(account, accountData(
                    savedAccount.getString("displayName"),
                    integer(savedAccount, "points", 0), balance - cost, badges,
                    Boolean.TRUE.equals(savedAccount.getBoolean("welcomeBonusClaimed")),
                    integer(savedAccount, "accountVersion", 0),
                    Boolean.TRUE.equals(savedAccount.getBoolean("legacyEventsMigrated"))),
                    SetOptions.merge());
            transaction.set(event, eventData("TITLE_UNLOCK",
                    "Unlocked " + title, -cost, eventId, null));
            return true;
        }).addOnSuccessListener(ignored -> callback.accept(null))
                .addOnFailureListener(callback::accept);
    }

    private static void writeLegacyEvents(
            FirebaseFirestore firestore, DocumentReference account,
            List<PointsTransaction> transactions, Consumer<Exception> callback) {
        Map<String, PointsTransaction> uniqueEvents = new HashMap<>();
        for (PointsTransaction transaction : transactions) {
            if (transaction.getStatus() == PointsTransaction.Status.CREDITED
                    && usable(transaction.getEventId())) {
                uniqueEvents.put(transaction.getEventId(), transaction);
            }
        }
        List<PointsTransaction> events = new ArrayList<>(uniqueEvents.values());
        writeLegacyEventBatch(firestore, account, events, 0, callback);
    }

    private static void writeLegacyEventBatch(
            FirebaseFirestore firestore, DocumentReference account,
            List<PointsTransaction> events, int start,
            Consumer<Exception> callback) {
        if (start >= events.size()) {
            account.update("legacyEventsMigrated", true,
                    "updatedAt", FieldValue.serverTimestamp())
                    .addOnSuccessListener(ignored -> callback.accept(null))
                    .addOnFailureListener(callback::accept);
            return;
        }
        int end = Math.min(start + LEGACY_BATCH_SIZE, events.size());
        WriteBatch batch = firestore.batch();
        for (int i = start; i < end; i++) {
            PointsTransaction legacy = events.get(i);
            DocumentReference reference = eventReference(account, legacy.getEventId());
            String type = isSupportedEventType(legacy.getEventType())
                    ? legacy.getEventType() : "LEGACY";
            Map<String, Object> data = eventData(type, legacy.getDescription(),
                    legacy.getAmount(), legacy.getEventId(),
                    new Date(legacy.getTimestampMillis()));
            String sourcePrefix = sourcePrefix(type);
            if (sourcePrefix != null
                    && legacy.getEventId().startsWith(sourcePrefix)) {
                data.put("sourceId", legacy.getEventId().substring(sourcePrefix.length()));
            }
            batch.set(reference, data, SetOptions.merge());
        }
        batch.commit()
                .addOnSuccessListener(ignored -> writeLegacyEventBatch(
                        firestore, account, events, end, callback))
                .addOnFailureListener(callback::accept);
    }

    private static PointsTransaction readTransaction(DocumentSnapshot document) {
        String description = document.getString("description");
        String eventType = document.getString("eventType");
        String statusValue = document.getString("status");
        Object rawAmount = document.get("amount");
        if (!usable(description) || !usable(eventType) || !(rawAmount instanceof Number)) {
            throw new IllegalArgumentException(
                    "An AquaPoints transaction is missing its description, type, or amount.");
        }
        PointsTransaction.Status status;
        try {
            status = PointsTransaction.Status.valueOf(
                    statusValue == null ? "CREDITED" : statusValue);
        } catch (IllegalArgumentException invalidStatus) {
            throw new IllegalArgumentException(
                    "An AquaPoints transaction has an invalid status.", invalidStatus);
        }
        Object rawTimestamp = document.get("createdAt");
        long time;
        if (rawTimestamp instanceof Timestamp) {
            time = ((Timestamp) rawTimestamp).toDate().getTime();
        } else if (rawTimestamp instanceof Date) {
            time = ((Date) rawTimestamp).getTime();
        } else if (rawTimestamp instanceof Number) {
            time = ((Number) rawTimestamp).longValue();
        } else {
            time = 0L;
        }
        return new PointsTransaction(document.getId(), eventType, description,
                ((Number) rawAmount).intValue(), status, time);
    }

    private static DocumentReference accountReference(FirebaseFirestore firestore, String userId) {
        return firestore.collection(GamificationLeaderboardStore.COLLECTION).document(userId);
    }

    private static DocumentReference eventReference(DocumentReference account, String eventId) {
        return account.collection(EVENT_COLLECTION).document(eventId);
    }

    @Nullable
    static String resolveAccountUid(
            @Nullable User user, @Nullable String firebaseUid,
            @Nullable String firebaseEmail, boolean anonymous) {
        if (user == null || anonymous || !usable(firebaseUid)
                || !usable(user.getEmail()) || !usable(firebaseEmail)
                || !user.getEmail().trim().equalsIgnoreCase(firebaseEmail.trim())) {
            return null;
        }
        return firebaseUid;
    }

    private static Map<String, Object> accountData(
            String displayName, int points, int balance, List<String> badges,
            boolean welcomeClaimed, int version, boolean legacyEventsMigrated) {
        Map<String, Object> data = new HashMap<>();
        data.put("displayName", displayName);
        data.put("points", points);
        data.put("balance", balance);
        data.put("badges", badges);
        data.put("accountVersion", version);
        data.put("welcomeBonusClaimed", welcomeClaimed);
        data.put("legacyEventsMigrated", legacyEventsMigrated);
        data.put("updatedAt", FieldValue.serverTimestamp());
        return data;
    }

    private static Map<String, Object> eventData(
            String eventType, String description, int amount, String eventId, @Nullable Date date) {
        Map<String, Object> data = new HashMap<>();
        data.put("eventType", eventType);
        data.put("description", description);
        data.put("amount", amount);
        data.put("status", PointsTransaction.Status.CREDITED.name());
        data.put("eventId", eventId);
        data.put("createdAt", date == null ? FieldValue.serverTimestamp() : new Timestamp(date));
        return data;
    }

    private static List<String> mergedBadges(
            DocumentSnapshot existing, List<String> legacyBadges) {
        Set<String> unique = new LinkedHashSet<>(readBadges(existing));
        for (String badge : legacyBadges) {
            if (usable(badge)) {
                unique.add(badge.trim());
            }
        }
        return new ArrayList<>(unique);
    }

    private static List<String> readBadges(DocumentSnapshot snapshot) {
        Object saved = snapshot.get("badges");
        if (!(saved instanceof List)) {
            return new ArrayList<>();
        }
        List<String> badges = new ArrayList<>();
        for (Object value : (List<?>) saved) {
            if (!(value instanceof String) || !usable((String) value)) {
                throw new IllegalArgumentException("AquaPoints account badges are invalid.");
            }
            badges.add(((String) value).trim());
        }
        return badges;
    }

    private static int integer(DocumentSnapshot snapshot, String key, int fallback) {
        Object value = snapshot.get(key);
        if (value == null) return fallback;
        if (!(value instanceof Number)) {
            throw new IllegalArgumentException("AquaPoints account field " + key + " is invalid.");
        }
        return ((Number) value).intValue();
    }

    private static String displayName(User user) {
        String fullName = user.getFullName().trim();
        return fullName.isEmpty() ? user.getUsername().trim() : fullName;
    }

    private static void validateEvent(
            String eventId, String eventType, int amount, String description) {
        if (!usable(eventId) || eventId.contains("/")
                || !usable(eventType) || !usable(description) || amount <= 0) {
            throw new IllegalArgumentException("Invalid AquaPoints award data.");
        }
    }

    private static boolean usable(String value) {
        return value != null && !value.trim().isEmpty();
    }

    @Nullable
    private static String sourcePrefix(String eventType) {
        switch (eventType) {
            case "REPORT_VALIDATED":
                return "report_";
            case "ME_TOO":
                return "metoo_";
            case "FIXED_CONFIRMATION":
                return "fixed_";
            case "FLOOD_TAG":
                return "flood_";
            default:
                return null;
        }
    }

    private static boolean isSupportedEventType(@Nullable String eventType) {
        return "WELCOME".equals(eventType)
                || "REPORT_VALIDATED".equals(eventType)
                || "ME_TOO".equals(eventType)
                || "FIXED_CONFIRMATION".equals(eventType)
                || "FLOOD_TAG".equals(eventType)
                || "TITLE_UNLOCK".equals(eventType);
    }

    private static int creditedFloodAwards(List<PointsTransaction> transactions) {
        int total = 0;
        for (PointsTransaction transaction : transactions) {
            if (transaction.getStatus() == PointsTransaction.Status.CREDITED
                    && transaction.getAmount() > 0
                    && "FLOOD_TAG".equals(transaction.getEventType())) {
                total = Math.addExact(total, transaction.getAmount());
            }
        }
        return total;
    }
}
