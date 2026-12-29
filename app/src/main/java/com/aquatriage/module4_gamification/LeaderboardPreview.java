package com.aquatriage.module4_gamification;

import java.util.ArrayList;
import java.util.List;

/** Builds compact leaderboard previews without losing the current user's rank. */
public final class LeaderboardPreview {

    private static final int PREVIEW_SIZE = 5;

    private LeaderboardPreview() {
    }

    public static List<LeaderboardEntry> topFive(List<LeaderboardEntry> rankedEntries) {
        int end = Math.min(PREVIEW_SIZE, rankedEntries.size());
        return new ArrayList<>(rankedEntries.subList(0, end));
    }

    public static List<LeaderboardEntry> topFiveAndCurrentUser(
            List<LeaderboardEntry> rankedEntries) {
        List<LeaderboardEntry> preview = topFive(rankedEntries);
        for (int i = PREVIEW_SIZE; i < rankedEntries.size(); i++) {
            LeaderboardEntry entry = rankedEntries.get(i);
            if (entry.isCurrentUser()) {
                preview.add(entry);
                break;
            }
        }
        return preview;
    }
}
