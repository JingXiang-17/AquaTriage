package com.aquatriage.module2_priority;

import java.util.ArrayList;
import java.util.List;

/** Admin queue filter chips (NAVIGATION.md §6.1). */
public final class QueueFilter {
    /** Status chip options. ALL_ACTIVE also includes Verified. */
    public enum StatusFilter {
        ALL_ACTIVE,
        PENDING,
        REOPENED,
        IN_PROGRESS;

        boolean matches(TicketStatus status) {
            switch (this) {
                case PENDING:
                    return status == TicketStatus.PENDING;
                case REOPENED:
                    return status == TicketStatus.REOPENED;
                case IN_PROGRESS:
                    return status == TicketStatus.IN_PROGRESS;
                case ALL_ACTIVE:
                default:
                    return status.isActive();
            }
        }
    }

    private QueueFilter() {
    }

    /**
     * @param department {@code null} means "All"
     * @return active tickets matching both chips, in the admin queue order
     */
    public static List<Ticket> apply(Iterable<Ticket> tickets,
                                     Department department,
                                     StatusFilter statusFilter) {
        StatusFilter status = statusFilter == null ? StatusFilter.ALL_ACTIVE : statusFilter;
        List<Ticket> matching = new ArrayList<>();
        for (Ticket ticket : tickets) {
            if (!ticket.isActive() || !status.matches(ticket.getStatus())) {
                continue;
            }
            if (department != null && ticket.getDepartment() != department) {
                continue;
            }
            matching.add(ticket);
        }
        return TicketPriorityQueue.of(matching).toSortedList();
    }
}
