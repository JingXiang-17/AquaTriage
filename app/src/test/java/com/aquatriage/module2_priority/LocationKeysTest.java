package com.aquatriage.module2_priority;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

public class LocationKeysTest {
    @Test
    public void joinsBuildingAndRoom() {
        assertEquals("BLOCKA-BILIKKULIAH2",
                LocationKeys.forBuildingAndRoom("Block A", "Bilik Kuliah 2"));
    }

    @Test
    public void smallSpellingDifferencesStillMatch() {
        String saved = LocationKeys.forBuildingAndRoom("Block A", "BK 2");
        assertEquals(saved, LocationKeys.forBuildingAndRoom("block-a", "BK2"));
        assertEquals(saved, LocationKeys.forBuildingAndRoom(" BLOCK A ", "bk.2"));
    }

    @Test
    public void differentRoomsDoNotMatch() {
        assertNotEquals(LocationKeys.forBuildingAndRoom("Block A", "BK 2"),
                LocationKeys.forBuildingAndRoom("Block A", "BK 3"));
        assertNotEquals(LocationKeys.forBuildingAndRoom("Block A", "BK 2"),
                LocationKeys.forBuildingAndRoom("Block B", "BK 2"));
    }

    @Test
    public void buildingAndRoomStaySeparate() {
        // "AB" + "C" must not collide with "A" + "BC".
        assertNotEquals(LocationKeys.forBuildingAndRoom("AB", "C"),
                LocationKeys.forBuildingAndRoom("A", "BC"));
    }

    @Test
    public void nullFieldsCountAsEmpty() {
        assertEquals("BLOCKA-", LocationKeys.forBuildingAndRoom("Block A", null));
        assertEquals("-", LocationKeys.forBuildingAndRoom(null, null));
    }
}
