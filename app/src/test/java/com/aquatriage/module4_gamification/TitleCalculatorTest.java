package com.aquatriage.module4_gamification;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class TitleCalculatorTest {

    @Test
    public void noTitleWhenNothingIsUnlocked() {
        List<Reward> rewards = Arrays.asList(new Reward("a", 0, 100), new Reward("b", 0, 200));

        assertNull(TitleCalculator.currentTitle(rewards));
    }

    @Test
    public void showsTheMostExpensiveUnlockedTitle() {
        Reward cheap = new Reward("a", 0, 100);
        Reward expensive = new Reward("b", 0, 300);
        Reward locked = new Reward("c", 0, 500);
        cheap.setUnlocked(true);
        expensive.setUnlocked(true);

        assertSame(expensive, TitleCalculator.currentTitle(Arrays.asList(cheap, expensive, locked)));
    }
}