package com.aquatriage.module4_gamification;

import android.content.Context;
import android.text.TextUtils;

import androidx.annotation.NonNull;

import com.aquatriage.General_Module.model.User;
import com.aquatriage.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.function.Consumer;

/** Shared Firestore source for student and admin AquaPoints rankings. */
public final class GamificationLeaderboardStore {

    static final String COLLECTION = "gamificationLeaderboard";

    private GamificationLeaderboardStore() {
    }

    public interface ScoresListener {
        void onScoresUpdated(@NonNull List<GamificationScore> scores);
        void onError(@NonNull Exception error);
    }

    public static ListenerRegistration observeScores(@NonNull ScoresListener listener) {
        return FirebaseFirestore.getInstance().collection(COLLECTION)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        listener.onError(error);
                        return;
                    }
                    if (snapshot == null) {
                        listener.onError(new IllegalStateException(
                                "The gamification leaderboard returned no snapshot."));
                        return;
                    }

                    List<GamificationScore> scores = new ArrayList<>();
                    try {
                        for (DocumentSnapshot document : snapshot.getDocuments()) {
                            scores.add(readScore(document));
                        }
                    } catch (IllegalArgumentException malformedScore) {
                        listener.onError(malformedScore);
                        return;
                    }
                    GamificationScore.sortByRank(scores);
                    listener.onScoresUpdated(scores);
                });
    }

    /** Seeds zero-score rows so existing accounts appear before they open Rewards. */
    public static void ensureEntriesForUsers(@NonNull List<User> users,
                                             @NonNull Consumer<Exception> onError) {
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        for (User user : users) {
            if (user.isAdmin()) {
                deleteScore(user.getId(), onError);
                continue;
            }
            String displayName = user.getFullName().trim();
            if (displayName.isEmpty()) {
                displayName = user.getUsername().trim();
            }
            if (displayName.isEmpty()) {
                onError.accept(new IllegalArgumentException(
                        "A user is missing a name for the leaderboard."));
                continue;
            }

            DocumentReference reference = firestore.collection(COLLECTION)
                    .document(user.getId());
            String initialName = displayName;
            firestore.runTransaction(transaction -> {
                DocumentSnapshot existing = transaction.get(reference);
                if (!existing.exists()) {
                    transaction.set(reference,
                            scoreData(initialName, 0, new ArrayList<>()));
                }
                return null;
            }).addOnFailureListener(onError::accept);
        }
    }

    public static void deleteScore(@NonNull String userId,
                                  @NonNull Consumer<Exception> callback) {
        FirebaseFirestore.getInstance().collection(COLLECTION)
                .document(userId)
                .delete()
                .addOnSuccessListener(ignored -> callback.accept(null))
                .addOnFailureListener(callback::accept);
    }

    public static List<LeaderboardEntry> toLeaderboardEntries(
            @NonNull Context context, @NonNull List<GamificationScore> scores,
            String currentUserId) {
        List<LeaderboardEntry> entries = new ArrayList<>(scores.size());
        for (int i = 0; i < scores.size(); i++) {
            GamificationScore score = scores.get(i);
            boolean isCurrentUser = currentUserId != null
                    && currentUserId.equals(score.getUserId());
            String name = isCurrentUser
                    ? context.getString(R.string.rewards_leaderboard_you_named,
                            score.getDisplayName())
                    : score.getDisplayName();
            String subtitle = score.getBadges().isEmpty()
                    ? context.getString(R.string.rewards_leaderboard_no_badges)
                    : context.getString(R.string.rewards_leaderboard_badges,
                            TextUtils.join(", ", score.getBadges()));
            entries.add(new LeaderboardEntry(name, subtitle,
                    score.getPoints(), isCurrentUser, i + 1));
        }
        return entries;
    }

    private static GamificationScore readScore(DocumentSnapshot document) {
        Map<String, Object> data = document.getData();
        if (data == null) {
            throw new IllegalArgumentException(
                    "A leaderboard entry has no data.");
        }
        Object nameValue = data.get("displayName");
        Object pointsValue = data.get("points");
        Object badgesValue = data.get("badges");
        if (!(nameValue instanceof String) || !(pointsValue instanceof Number)
                || !(badgesValue instanceof List)) {
            throw new IllegalArgumentException(
                    "A leaderboard entry is missing valid points, name, or badges.");
        }

        List<String> badges = new ArrayList<>();
        for (Object badge : (List<?>) badgesValue) {
            if (!(badge instanceof String) || ((String) badge).trim().isEmpty()) {
                throw new IllegalArgumentException(
                        "A leaderboard entry contains an invalid badge.");
            }
            badges.add(((String) badge).trim());
        }
        Object balanceValue = data.get("balance");
        int balance = balanceValue instanceof Number
                ? ((Number) balanceValue).intValue() : 0;
        return new GamificationScore(document.getId(), (String) nameValue,
                ((Number) pointsValue).intValue(), balance, badges);
    }

    private static Map<String, Object> scoreData(String displayName, int points,
                                                  List<String> badges) {
        Map<String, Object> data = new HashMap<>();
        data.put("displayName", displayName);
        data.put("points", points);
        data.put("balance", 0);
        data.put("badges", badges);
        data.put("accountVersion", 0);
        data.put("welcomeBonusClaimed", false);
        data.put("legacyEventsMigrated", false);
        data.put("updatedAt", FieldValue.serverTimestamp());
        return data;
    }
}
