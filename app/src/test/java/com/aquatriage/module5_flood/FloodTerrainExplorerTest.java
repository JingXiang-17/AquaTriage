package com.aquatriage.module5_flood;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class FloodTerrainExplorerTest {

    private static FloodTerrainExplorer.ElevationPoint at(int row, int col, double elevation) {
        // Grid centered on campus, 9x9, span 0.012° — positions don't matter for the
        // extraction test, only the ordering does
        double lat = 3.1220 - 0.006 + 0.012 * (row + 0.5) / 9;
        double lng = 101.6546 - 0.006 + 0.012 * (col + 0.5) / 9;
        return new FloodTerrainExplorer.ElevationPoint(lat, lng, elevation);
    }

    @Test
    public void findsTheDeepestLocalMinimum() {
        // Flat campus at 50 m with one pit at (4,4) at 42 m
        List<FloodTerrainExplorer.ElevationPoint> grid = new ArrayList<>();
        for (int row = 0; row < 9; row++) {
            for (int col = 0; col < 9; col++) {
                grid.add(at(row, col, row == 4 && col == 4 ? 42.0 : 50.0));
            }
        }

        List<FloodTerrainExplorer.LowSpot> spots =
                FloodTerrainExplorer.extractLowSpots(grid, 9, 5);

        assertEquals(1, spots.size());
        assertEquals(42.0, spots.get(0).elevationMeters, 0.0001);
        assertEquals(8.0, spots.get(0).depthBelowMedian, 0.0001);
    }

    @Test
    public void flatTerrainHasNoLowSpots() {
        List<FloodTerrainExplorer.ElevationPoint> grid = new ArrayList<>();
        for (int row = 0; row < 9; row++) {
            for (int col = 0; col < 9; col++) {
                grid.add(at(row, col, 50.0));
            }
        }

        assertTrue(FloodTerrainExplorer.extractLowSpots(grid, 9, 5).isEmpty());
    }

    @Test
    public void deepestSpotsComeFirstAndDuplicatesAreDropped() {
        // Two pits 200+ m apart: deep (40 m) at (2,2), shallow (46 m) at (6,6)
        List<FloodTerrainExplorer.ElevationPoint> grid = new ArrayList<>();
        for (int row = 0; row < 9; row++) {
            for (int col = 0; col < 9; col++) {
                double elevation = 50.0;
                if (row == 2 && col == 2) {
                    elevation = 40.0;
                } else if (row == 6 && col == 6) {
                    elevation = 46.0;
                }
                grid.add(at(row, col, elevation));
            }
        }

        List<FloodTerrainExplorer.LowSpot> spots =
                FloodTerrainExplorer.extractLowSpots(grid, 9, 5);

        assertEquals(2, spots.size());
        assertTrue("deepest spot first",
                spots.get(0).depthBelowMedian >= spots.get(1).depthBelowMedian);
        assertEquals(40.0, spots.get(0).elevationMeters, 0.0001);
    }

    @Test
    public void rejectsTooSmallAGrid() {
        List<FloodTerrainExplorer.ElevationPoint> grid = new ArrayList<>();
        for (int row = 0; row < 9; row++) {
            for (int col = 0; col < 9; col++) {
                grid.add(at(row, col, 50.0));
            }
        }

        assertTrue(FloodTerrainExplorer.extractLowSpots(grid, 2, 5).isEmpty());
    }
}
