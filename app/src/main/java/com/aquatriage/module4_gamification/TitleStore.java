package com.aquatriage.module4_gamification;

import android.content.Context;
import android.content.SharedPreferences;

/** Saves which titles each user has unlocked, and when, on this device. */
final class TitleStore {

    private static final String PREFERENCES = "m4_titles";

    private final SharedPreferences preferences;
    private final String userId;

    TitleStore(Context context, String userId) {
        this.preferences = context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        this.userId = userId;
    }

    /** Time the title was unlocked, or 0 if it is still locked. */
    long unlockedAt(String rewardId) {
        return preferences.getLong(key(rewardId), 0L);
    }

    void markUnlocked(String rewardId, long timeMillis) {
        preferences.edit().putLong(key(rewardId), timeMillis).apply();
    }

    private String key(String rewardId) {
        return userId + "/" + rewardId;
    }
}