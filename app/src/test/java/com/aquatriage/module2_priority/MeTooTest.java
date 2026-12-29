package com.aquatriage.module2_priority;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static com.aquatriage.module2_priority.TestTickets.pending;
import static com.aquatriage.module2_priority.TestTickets.ticket;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class MeTooTest {
    @Test
    public void recordsVoteAndRaisesScore() {
        Ticket ticket = pending("a", 100, 0, 0L);

        MeTooResult result = MeTooResult.apply(ticket, "student_x");

        assertEquals(MeTooResult.Outcome.RECORDED, result.getOutcome());
        assertEquals(1, result.getTicket().getMeTooCount());
        assertEquals(101.0, PriorityCalculator.calculateScore(result.getTicket()), 0.0001);
    }

    @Test
    public void sameUserCannotVoteTwice() {
        Ticket voted = pending("a", 100, 0, 0L).withMeToo("student_x");

        MeTooResult result = MeTooResult.apply(voted, "student_x");

        assertEquals(MeTooResult.Outcome.ALREADY_VOTED, result.getOutcome());
        assertSame(voted, result.getTicket());
    }

    @Test
    public void reporterCannotUpvoteOwnTicket() {
        Ticket ticket = pending("a", 100, 0, 0L);
        assertEquals(MeTooResult.Outcome.OWN_REPORT,
                MeTooResult.apply(ticket, ticket.getReporterId()).getOutcome());
    }

    @Test
    public void resolvedTicketRejectsVotes() {
        Ticket resolved = ticket("a", "R", 100, 0, TicketStatus.RESOLVED, 0L);
        assertEquals(MeTooResult.Outcome.TICKET_CLOSED,
                MeTooResult.apply(resolved, "student_x").getOutcome());
    }

    @Test
    public void inMemoryRepositoryStoresRecordedVote() {
        InMemoryTicketRepository repository =
                new InMemoryTicketRepository(Collections.singletonList(pending("a", 100, 0, 0L)));
        final MeTooResult[] seen = new MeTooResult[1];
        repository.recordMeToo("a", "student_x", new TicketRepository.Callback<MeTooResult>() {
            @Override
            public void onSuccess(MeTooResult result) {
                seen[0] = result;
            }

            @Override
            public void onError(Exception error) {
                throw new AssertionError(error);
            }
        });
        assertEquals(MeTooResult.Outcome.RECORDED, seen[0].getOutcome());

        final Ticket[] stored = new Ticket[1];
        repository.getTicket("a", new TicketRepository.Callback<Ticket>() {
            @Override
            public void onSuccess(Ticket result) {
                stored[0] = result;
            }

            @Override
            public void onError(Exception error) {
                throw new AssertionError(error);
            }
        });
        assertEquals(1, stored[0].getMeTooCount());
    }

    @Test
    public void firestoreCountAndPersistedVotersAreBothPreserved() {
        Ticket ticket = new Ticket("a", "R", "Room R", "Leak", 10,
                Department.JPPHB, TicketStatus.PENDING, "reporter", 0L,
                Arrays.asList("student_x", "student_y"), "report-a", 4);

        assertEquals(4, ticket.getMeTooCount());
        assertEquals(2, ticket.getMeTooUserIds().size());
        assertEquals(MeTooResult.Outcome.ALREADY_VOTED,
                MeTooResult.apply(ticket, "student_x").getOutcome());
        assertEquals(5, ticket.withMeToo("student_z").getMeTooCount());
    }
}
