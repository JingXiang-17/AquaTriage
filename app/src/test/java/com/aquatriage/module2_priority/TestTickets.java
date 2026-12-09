package com.aquatriage.module2_priority;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Small builder so tests stay readable. */
final class TestTickets {
    private TestTickets() {
    }

    static Ticket ticket(String id, String locationId, int litres, int meToo,
                         TicketStatus status, long createdAt) {
        return ticket(id, locationId, litres, meToo, status, createdAt, Department.JPPHB);
    }

    static Ticket ticket(String id, String locationId, int litres, int meToo,
                         TicketStatus status, long createdAt, Department department) {
        String[] voters = new String[meToo];
        for (int i = 0; i < meToo; i++) {
            voters[i] = id + "_voter" + i;
        }
        List<String> voterList = meToo == 0
                ? Collections.<String>emptyList() : Arrays.asList(voters);
        return new Ticket(id, locationId, "Label " + locationId, "Leaking tap", litres,
                department, status, "reporter_" + id, createdAt, voterList);
    }

    static Ticket pending(String id, int litres, int meToo, long createdAt) {
        return ticket(id, "LOC-" + id, litres, meToo, TicketStatus.PENDING, createdAt);
    }
}
