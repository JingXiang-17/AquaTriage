package com.aquatriage.module2_priority;

import java.util.List;

/**
 * Where Module 2 reads and updates tickets.
 *
 * <p>Today the app uses {@link InMemoryTicketRepository} with sample data. When Firebase is
 * added, write a {@code FirestoreTicketRepository} that implements this interface (run the
 * Me Too inside a Firestore transaction using {@link MeTooResult#apply(Ticket, String)}) and
 * switch it in {@link TicketRepositoryProvider}. Nothing else in Module 2 has to change.</p>
 *
 * <p>Methods are callback-based because Firestore is asynchronous. Implementations must call
 * the callback on the main thread.</p>
 */
public interface TicketRepository {
    interface Callback<T> {
        void onSuccess(T result);

        void onError(Exception error);
    }

    /** All open tickets, for the admin queue. */
    void getActiveTickets(Callback<List<Ticket>> callback);

    /** Open tickets at one room, for the duplicate check. */
    void getActiveTicketsAtLocation(String locationId, Callback<List<Ticket>> callback);

    /** One ticket by ID; succeeds with {@code null} if it does not exist. */
    void getTicket(String ticketId, Callback<Ticket> callback);

    /** Applies a Me Too atomically and returns the outcome. */
    void recordMeToo(String ticketId, String userId, Callback<MeTooResult> callback);

    /** Drops the ticket linked to a withdrawn report (no longer in the queue). */
    void removeByReportId(String reportId);
}
