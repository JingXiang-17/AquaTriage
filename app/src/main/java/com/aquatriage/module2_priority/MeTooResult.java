package com.aquatriage.module2_priority;

import java.util.Objects;

/**
 * Outcome of a Me Too tap. The rules live in {@link #apply(Ticket, String)} so the in-memory
 * repository and the future Firestore transaction use exactly the same logic.
 */
public final class MeTooResult {
    public enum Outcome {
        /** Vote counted; {@link #getTicket()} has the new count. */
        RECORDED,
        /** This user already tapped Me Too on this ticket. */
        ALREADY_VOTED,
        /** The user filed this ticket themselves (anti-farming). */
        OWN_REPORT,
        /** The ticket was resolved before the vote arrived. */
        TICKET_CLOSED
    }

    private final Outcome outcome;
    private final Ticket ticket;

    private MeTooResult(Outcome outcome, Ticket ticket) {
        this.outcome = outcome;
        this.ticket = ticket;
    }

    public Outcome getOutcome() {
        return outcome;
    }

    /** The ticket after the attempt (unchanged unless the outcome is RECORDED). */
    public Ticket getTicket() {
        return ticket;
    }

    public boolean isRecorded() {
        return outcome == Outcome.RECORDED;
    }

    public static MeTooResult fromOutcome(Outcome outcome, Ticket ticket) {
        return new MeTooResult(Objects.requireNonNull(outcome, "outcome"),
                Objects.requireNonNull(ticket, "ticket"));
    }

    public static MeTooResult apply(Ticket ticket, String userId) {
        Objects.requireNonNull(ticket, "ticket");
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("userId must not be empty.");
        }
        if (!ticket.isActive()) {
            return new MeTooResult(Outcome.TICKET_CLOSED, ticket);
        }
        if (ticket.getReporterId().equals(userId)) {
            return new MeTooResult(Outcome.OWN_REPORT, ticket);
        }
        if (ticket.getMeTooUserIds().contains(userId)) {
            return new MeTooResult(Outcome.ALREADY_VOTED, ticket);
        }
        return new MeTooResult(Outcome.RECORDED, ticket.withMeToo(userId));
    }
}
