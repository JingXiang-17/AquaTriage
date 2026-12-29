package com.aquatriage.module4_gamification;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LeaderboardPreviewTest {

    @Test
    public void adminPreviewContainsOnlyTheTopFive() {
        List<LeaderboardEntry> preview = LeaderboardPreview.topFive(rankedEntries(8));

        assertEquals(5, preview.size());
        assertEquals(5, preview.get(4).getRank());
    }

    @Test
    public void includesCurrentUserOutsideTopFiveAtTheirActualRank() {
        List<LeaderboardEntry> entries = rankedEntries(8);
        entries.set(7, new LeaderboardEntry("You", "", 10, true, 8));

        List<LeaderboardEntry> preview =
                LeaderboardPreview.topFiveAndCurrentUser(entries);

        assertEquals(6, preview.size());
        assertEquals(8, preview.get(5).getRank());
        assertTrue(preview.get(5).isCurrentUser());
    }

    @Test
    public void doesNotDuplicateCurrentUserAlreadyInTopFive() {
        List<LeaderboardEntry> entries = rankedEntries(8);
        entries.set(2, new LeaderboardEntry("You", "", 80, true, 3));

        List<LeaderboardEntry> preview =
                LeaderboardPreview.topFiveAndCurrentUser(entries);

        assertEquals(5, preview.size());
        assertEquals(3, preview.get(2).getRank());
        assertTrue(preview.get(2).isCurrentUser());
    }

    private List<LeaderboardEntry> rankedEntries(int count) {
        List<LeaderboardEntry> entries = new ArrayList<>();
        for (int rank = 1; rank <= count; rank++) {
            entries.add(new LeaderboardEntry("User " + rank, "", 100 - rank,
                    false, rank));
        }
        return entries;
    }
}
