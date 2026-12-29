package com.aquatriage.module2_priority;

/**
 * Ticket lifecycle states from PRD Module 3 / NAVIGATION.md §5.1.
 * Module 3 owns the transitions; Module 2 only needs to know which states are "open".
 */
public enum TicketStatus {
    PENDING,
    VERIFIED,
    IN_PROGRESS,
    RESOLVED,
    REOPENED,
    REJECTED;

    /** Open tickets take part in duplicate checks and appear in the admin queue. */
    public boolean isActive() {
        return this != RESOLVED && this != REJECTED;
    }
}
