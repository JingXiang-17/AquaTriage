package com.aquatriage.module2_priority;

import java.util.Optional;

/**
 * Same-location duplicate check (FR-4, NAVIGATION.md §4 step 4).
 *
 * <p>Matches on the room's {@code locationId} from Module 1's AI result. There is no GPS
 * radius: NAVIGATION.md says "No separate distance radius is used".</p>
 */
public final class DuplicateChecker {
    private DuplicateChecker() {
    }

    /**
     * Finds the open ticket to show in the duplicate bottom sheet.
     *
     * <p>If several open tickets exist for the room, the most urgent one is returned, because
     * that is the ticket a Me Too helps most.</p>
     *
     * @return the ticket, or empty if the user should go straight to the verification form
     */
    public static Optional<Ticket> findOpenTicket(Iterable<Ticket> tickets, String locationId) {
        if (locationId == null || locationId.trim().isEmpty()) {
            return Optional.empty();
        }
        Ticket best = null;
        for (Ticket ticket : tickets) {
            if (!ticket.isActive() || !ticket.getLocationId().equals(locationId)) {
                continue;
            }
            if (best == null || PriorityCalculator.QUEUE_ORDER.compare(ticket, best) < 0) {
                best = ticket;
            }
        }
        return Optional.ofNullable(best);
    }
}
