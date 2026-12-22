package com.aquatriage.module4_gamification;

import androidx.annotation.Nullable;

import java.util.List;

/** Picks the title to display. Plain Java so it can be unit tested. */
final class TitleCalculator {

    private TitleCalculator() {
    }

    /** The most expensive unlocked title, or null if none is unlocked. */
    @Nullable
    static Reward currentTitle(List<Reward> rewards) {
        Reward best = null;
        for (Reward reward : rewards) {
            if (reward.isUnlocked() && (best == null || reward.getCost() > best.getCost())) {
                best = reward;
            }
        }
        return best;
    }
}