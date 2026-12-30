package com.aquatriage.module2_priority;

import java.util.Locale;

/**
 * The room key the duplicate check matches on. Both sides must use this one method:
 * {@link FirestoreTicketRepository} when turning a saved report into a ticket, and
 * Module 1 when it looks for an open ticket after AI triage or manual entry.
 *
 * <p>Keys are worked out on the fly and never stored, so changing this method changes
 * both sides together.</p>
 */
public final class LocationKeys {
    private LocationKeys() {
    }

    /**
     * Upper-cases building and room and drops spaces and punctuation, so small spelling
     * differences between AI reads still match: "Block A" + "BK 2", "block-a" + "BK2" →
     * "BLOCKA-BK2". Null counts as empty.
     */
    public static String forBuildingAndRoom(String building, String room) {
        return normalize(building) + "-" + normalize(room);
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.toUpperCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }
}
