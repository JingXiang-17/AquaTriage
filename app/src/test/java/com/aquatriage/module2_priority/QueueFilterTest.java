package com.aquatriage.module2_priority;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static com.aquatriage.module2_priority.TestTickets.ticket;
import static org.junit.Assert.assertEquals;

public class QueueFilterTest {
    private final List<Ticket> tickets = Arrays.asList(
            ticket("jp-pending", "L1", 100, 0, TicketStatus.PENDING, 0L, Department.JPPHB),
            ticket("jp-verified", "L2", 900, 0, TicketStatus.VERIFIED, 0L, Department.JPPHB),
            ticket("kk-reopened", "L3", 5, 0, TicketStatus.REOPENED, 0L,
                    Department.KOLEJ_KEDIAMAN),
            ticket("kk-resolved", "L4", 999, 0, TicketStatus.RESOLVED, 0L,
                    Department.KOLEJ_KEDIAMAN));

    @Test
    public void allActiveExcludesResolvedAndIsSorted() {
        List<Ticket> result = QueueFilter.apply(tickets, null, QueueFilter.StatusFilter.ALL_ACTIVE);
        assertEquals(3, result.size());
        assertEquals("kk-reopened", result.get(0).getId());
        assertEquals("jp-verified", result.get(1).getId());
        assertEquals("jp-pending", result.get(2).getId());
    }

    @Test
    public void filtersByDepartment() {
        List<Ticket> result = QueueFilter.apply(tickets, Department.KOLEJ_KEDIAMAN,
                QueueFilter.StatusFilter.ALL_ACTIVE);
        assertEquals(1, result.size());
        assertEquals("kk-reopened", result.get(0).getId());
    }

    @Test
    public void filtersByStatus() {
        List<Ticket> result = QueueFilter.apply(tickets, null, QueueFilter.StatusFilter.PENDING);
        assertEquals(1, result.size());
        assertEquals("jp-pending", result.get(0).getId());
    }
}
