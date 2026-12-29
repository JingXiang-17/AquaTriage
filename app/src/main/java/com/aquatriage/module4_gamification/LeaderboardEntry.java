package com.aquatriage.module4_gamification;

/** One row in a leaderboard: a student, or a faculty/college. */
public final class LeaderboardEntry {

    private final String name;
    private final String subtitle;       // faculty/college for students, contributor count for faculties
    private final int points;
    private final boolean isCurrentUser; // highlights the current user's row
    private final int rank;

    public LeaderboardEntry(String name, String subtitle, int points, boolean isCurrentUser) {
        this(name, subtitle, points, isCurrentUser, 0);
    }

    public LeaderboardEntry(String name, String subtitle, int points, boolean isCurrentUser,
                            int rank) {
        this.name = name;
        this.subtitle = subtitle;
        this.points = points;
        this.isCurrentUser = isCurrentUser;
        this.rank = rank;
    }

    public String getName() {
        return name;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public int getPoints() {
        return points;
    }

    public boolean isCurrentUser() {
        return isCurrentUser;
    }

    public int getRank() {
        return rank;
    }
}