package com.aquatriage.module2_priority;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Made-up tickets for the Module 2 demo. Location IDs and labels are placeholders until
 * Module 1's campus registry (Faculty → Building → Room) exists.
 */
public final class SampleTickets {
    public static final String LOCATION_WITH_OPEN_TICKET = "FSKTM-A-BK2";
    public static final String LOCATION_WITHOUT_TICKET = "FSKTM-B-MK3";

    private static final long HOUR = 60L * 60L * 1000L;

    private SampleTickets() {
    }

    public static List<Ticket> create(long nowMillis) {
        List<Ticket> tickets = new ArrayList<>();
        tickets.add(new Ticket("T-1001", LOCATION_WITH_OPEN_TICKET, "FSKTM · Bilik Kuliah 2",
                "Running toilet", 600, Department.FACULTY_FACILITIES, TicketStatus.PENDING,
                "student_a", nowMillis - 5 * HOUR, Arrays.asList("student_b", "student_c")));
        tickets.add(new Ticket("T-1002", "KK10-B1-TOILET2", "KK10 · Block B · Toilet 2",
                "Pipe burst", 1200, Department.KOLEJ_KEDIAMAN, TicketStatus.IN_PROGRESS,
                "student_d", nowMillis - 26 * HOUR, Collections.<String>emptyList()));
        tickets.add(new Ticket("T-1003", "FSKTM-A-PANTRY", "FSKTM · Level 1 Pantry",
                "Water dispenser not dispensing", 0, Department.FACULTY_FACILITIES,
                TicketStatus.VERIFIED, "staff_a", nowMillis - 3 * HOUR,
                Arrays.asList("student_e", "student_f", "student_g", "student_h")));
        tickets.add(new Ticket("T-1004", "KK12-A-SHOWER1", "KK12 · Block A · Shower 1",
                "Leaking tap", 90, Department.KOLEJ_KEDIAMAN, TicketStatus.REOPENED,
                "student_i", nowMillis - 72 * HOUR, Collections.singletonList("student_j")));
        tickets.add(new Ticket("T-1005", "FSKTM-C-OUTDOOR", "FSKTM · Block C · Garden tap",
                "Leaking tap", 90, Department.JPPHB, TicketStatus.PENDING,
                "student_k", nowMillis - HOUR, Collections.<String>emptyList()));
        tickets.add(new Ticket("T-1006", "KK10-A-TOILET1", "KK10 · Block A · Toilet 1",
                "Running toilet", 600, Department.KOLEJ_KEDIAMAN, TicketStatus.RESOLVED,
                "student_l", nowMillis - 96 * HOUR, Collections.<String>emptyList()));
        return tickets;
    }
}
