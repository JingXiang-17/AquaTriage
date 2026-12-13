package com.aquatriage.module2_priority;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;

import static com.aquatriage.module2_priority.TestTickets.pending;
import static com.aquatriage.module2_priority.TestTickets.ticket;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TicketPriorityQueueTest {
    @Test
    public void pollsInPriorityOrder() {
        TicketPriorityQueue queue = new TicketPriorityQueue();
        queue.add(pending("low", 10, 0, 0L));
        queue.add(pending("high", 1200, 0, 0L));
        queue.add(pending("mid", 300, 0, 0L));

        assertEquals("high", queue.poll().getId());
        assertEquals("mid", queue.poll().getId());
        assertEquals("low", queue.poll().getId());
        assertTrue(queue.isEmpty());
    }

    @Test
    public void updateMovesTicketAfterMeToo() {
        TicketPriorityQueue queue = new TicketPriorityQueue();
        Ticket a = pending("a", 100, 0, 0L);
        queue.add(a);
        queue.add(pending("b", 101, 0, 0L));
        assertEquals("b", queue.peek().getId());

        queue.update(a.withMeToo("u1").withMeToo("u2"));

        assertEquals("a", queue.peek().getId());
        assertEquals(2, queue.peek().getMeTooCount());
        assertEquals(2, queue.size());
    }

    @Test
    public void updateMovesTicketDownWhenItBecomesLessUrgent() {
        TicketPriorityQueue queue = new TicketPriorityQueue();
        Ticket reopened = ticket("r", "LOC-r", 5, 0, TicketStatus.REOPENED, 0L);
        queue.add(reopened);
        queue.add(pending("p", 50, 0, 0L));
        assertEquals("r", queue.peek().getId());

        queue.update(reopened.withStatus(TicketStatus.IN_PROGRESS));

        assertEquals("p", queue.peek().getId());
    }

    @Test
    public void removeByIdKeepsHeapValid() {
        TicketPriorityQueue queue = new TicketPriorityQueue();
        for (int i = 0; i < 10; i++) {
            queue.add(pending("t" + i, i * 10, 0, 0L));
        }
        assertEquals("t4", queue.remove("t4").getId());
        assertNull(queue.remove("missing"));
        assertFalse(queue.contains("t4"));

        List<Ticket> sorted = queue.toSortedList();
        assertEquals(9, sorted.size());
        assertEquals("t9", sorted.get(0).getId());
        assertEquals("t0", sorted.get(8).getId());
    }

    @Test
    public void toSortedListLeavesQueueUnchanged() {
        TicketPriorityQueue queue = new TicketPriorityQueue();
        queue.add(pending("a", 1, 0, 0L));
        queue.add(pending("b", 2, 0, 0L));
        queue.toSortedList();
        assertEquals(2, queue.size());
        assertEquals("b", queue.peek().getId());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsDuplicateIds() {
        TicketPriorityQueue queue = new TicketPriorityQueue();
        queue.add(pending("a", 1, 0, 0L));
        queue.add(pending("a", 2, 0, 0L));
    }

    @Test(expected = NoSuchElementException.class)
    public void pollOnEmptyQueueThrows() {
        new TicketPriorityQueue().poll();
    }

    @Test(expected = NoSuchElementException.class)
    public void updateUnknownTicketThrows() {
        new TicketPriorityQueue().update(pending("a", 1, 0, 0L));
    }

    /** Random adds, updates and removes must always match a plain sort. */
    @Test
    public void matchesSortedListUnderRandomOperations() {
        Random random = new Random(42);
        TicketPriorityQueue queue = new TicketPriorityQueue();
        List<Ticket> reference = new ArrayList<>();

        for (int step = 0; step < 2000; step++) {
            int action = random.nextInt(4);
            if (action <= 1 || reference.isEmpty()) {
                Ticket ticket = pending("t" + step, random.nextInt(50) * 10,
                        random.nextInt(4), random.nextInt(100));
                queue.add(ticket);
                reference.add(ticket);
            } else if (action == 2) {
                int index = random.nextInt(reference.size());
                Ticket updated = reference.get(index).withMeToo("voter" + step);
                if (random.nextBoolean()) {
                    updated = updated.withStatus(TicketStatus.REOPENED);
                }
                queue.update(updated);
                reference.set(index, updated);
            } else {
                Ticket removed = reference.remove(random.nextInt(reference.size()));
                assertEquals(removed, queue.remove(removed.getId()));
            }
            assertEquals(reference.size(), queue.size());
        }

        Collections.sort(reference, PriorityCalculator.QUEUE_ORDER);
        assertEquals(reference, queue.toSortedList());
    }
}
