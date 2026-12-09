package com.aquatriage.module2_priority;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static com.aquatriage.module2_priority.TestTickets.ticket;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class DuplicateCheckerTest {
    @Test
    public void findsOpenTicketAtSameRoom() {
        List<Ticket> tickets = Arrays.asList(
                ticket("a", "ROOM-1", 100, 0, TicketStatus.PENDING, 0L),
                ticket("b", "ROOM-2", 100, 0, TicketStatus.PENDING, 0L));

        Optional<Ticket> found = DuplicateChecker.findOpenTicket(tickets, "ROOM-1");

        assertEquals("a", found.get().getId());
    }

    @Test
    public void ignoresResolvedTickets() {
        List<Ticket> tickets = Collections.singletonList(
                ticket("a", "ROOM-1", 100, 0, TicketStatus.RESOLVED, 0L));

        assertFalse(DuplicateChecker.findOpenTicket(tickets, "ROOM-1").isPresent());
    }

    @Test
    public void treatsEveryOpenStatusAsDuplicate() {
        for (TicketStatus status : TicketStatus.values()) {
            List<Ticket> tickets = Collections.singletonList(
                    ticket("a", "ROOM-1", 100, 0, status, 0L));
            assertEquals(status.isActive(),
                    DuplicateChecker.findOpenTicket(tickets, "ROOM-1").isPresent());
        }
    }

    @Test
    public void picksMostUrgentWhenRoomHasSeveral() {
        List<Ticket> tickets = Arrays.asList(
                ticket("small", "ROOM-1", 10, 0, TicketStatus.PENDING, 0L),
                ticket("big", "ROOM-1", 900, 0, TicketStatus.VERIFIED, 0L));

        assertEquals("big", DuplicateChecker.findOpenTicket(tickets, "ROOM-1").get().getId());
    }

    @Test
    public void emptyLocationNeverMatches() {
        List<Ticket> tickets = Collections.singletonList(
                ticket("a", "ROOM-1", 100, 0, TicketStatus.PENDING, 0L));
        assertFalse(DuplicateChecker.findOpenTicket(tickets, "").isPresent());
        assertFalse(DuplicateChecker.findOpenTicket(tickets, null).isPresent());
    }
}
