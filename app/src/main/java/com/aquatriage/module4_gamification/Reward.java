package com.aquatriage.module4_gamification;

import androidx.annotation.StringRes;

/** One item in the rewards catalog. */
public final class Reward {

    private final String id;
    @StringRes
    private final int titleRes;  // string resource for the reward name
    private final int cost;      // cost in AquaPoints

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
}