package com.aquatriage.module4_gamification;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Public ranking data shared by the student and admin leaderboards. */
public final class GamificationScore {

    private static final Comparator<GamificationScore> RANKING_ORDER =
            Comparator.comparingInt(GamificationScore::getPoints).reversed()
                    .thenComparing(Comparator.comparingInt(
                            (GamificationScore score) -> score.badges.size()).reversed())
                    .thenComparing(GamificationScore::getDisplayName,
                            String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(GamificationScore::getUserId);

    private final String userId;
    private final String displayName;
    private final int points;
    private final int balance;
    private final List<String> badges;

    public GamificationScore(String userId, String displayName, int points,
                             List<String> badges) {
        this(userId, displayName, points, 0, badges);
    }

    public GamificationScore(String userId, String displayName, int points, int balance,
                             List<String> badges) {
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("A leaderboard user ID is required.");
        }
        if (displayName == null || displayName.trim().isEmpty()) {
            throw new IllegalArgumentException("A leaderboard display name is required.");
        }
        if (points < 0) {
            throw new IllegalArgumentException("Leaderboard points cannot be negative.");
        }
        if (balance < 0) {
            throw new IllegalArgumentException("AquaPoints balance cannot be negative.");
        }
        if (badges == null) {
            throw new IllegalArgumentException("Leaderboard badges are required.");
        }
        this.userId = userId;
        this.displayName = displayName.trim();
        this.points = points;
        this.balance = balance;
        this.badges = Collections.unmodifiableList(new ArrayList<>(badges));
    }

    public String getUserId() {
        return userId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getPoints() {
        return points;
    }

    public int getBalance() {
        return balance;
    }

    public List<String> getBadges() {
        return badges;
    }

    public static void sortByRank(List<GamificationScore> scores) {
        scores.sort(RANKING_ORDER);
    }
}
