package com.aquatriage.module4_gamification;

import androidx.annotation.StringRes;

/** One title in the rewards catalog. A title can be unlocked once. */
public final class Reward {

    private final String id;
    @StringRes
    private final int titleRes;  // string resource for the title name
    private final int cost;      // cost in AquaPoints
    private boolean unlocked;

    public Reward(String id, @StringRes int titleRes, int cost) {
        this.id = id;
        this.titleRes = titleRes;
        this.cost = cost;
    }

    public String getId() {
        return id;
    }

    public int getTitleRes() {
        return titleRes;
    }

    public int getCost() {
        return cost;
    }
    public boolean isUnlocked() {
        return unlocked;
    }

    public void setUnlocked(boolean unlocked) {
        this.unlocked = unlocked;
    }
}
