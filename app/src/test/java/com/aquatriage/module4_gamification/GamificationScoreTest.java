package com.aquatriage.module4_gamification;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;

public class GamificationScoreTest {

    @Test
    public void ranksByPointsThenBadgeCountThenName() {
        ArrayList<GamificationScore> scores = new ArrayList<>(Arrays.asList(
                new GamificationScore("user-c", "Zara", 80,
                        Arrays.asList("Water Watcher", "Leak Hunter")),
                new GamificationScore("user-a", "Aina", 100,
                        Arrays.asList("Water Watcher")),
                new GamificationScore("user-d", "Mira", 80,
                        Arrays.asList("Water Watcher", "Leak Hunter")),
                new GamificationScore("user-b", "Ben", 80,
                        Arrays.asList("Water Watcher"))));

        GamificationScore.sortByRank(scores);

        assertEquals(Arrays.asList("user-a", "user-d", "user-c", "user-b"),
                Arrays.asList(scores.get(0).getUserId(), scores.get(1).getUserId(),
                        scores.get(2).getUserId(), scores.get(3).getUserId()));
    }
}
