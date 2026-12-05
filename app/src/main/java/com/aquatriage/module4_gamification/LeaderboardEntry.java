package com.aquatriage.module4_gamification;

/** One row in a leaderboard: a student, or a faculty/college. */
public final class LeaderboardEntry {

    private final String name;
    private final String subtitle;       // faculty/college for students, contributor count for faculties
    private final int points;
    private final boolean isCurrentUser; // highlights "You" or your own faculty

    public LeaderboardEntry(String name, String subtitle, int points, boolean isCurrentUser) {
        this.name = name;
        this.subtitle = subtitle;
        this.points = points;
        this.isCurrentUser = isCurrentUser;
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
}