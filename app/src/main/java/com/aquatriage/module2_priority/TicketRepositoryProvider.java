package com.aquatriage.module2_priority;

/**
 * Single place that decides which {@link TicketRepository} Module 2 uses.
 * Swap the in-memory version for a Firestore version here when the backend is ready.
 */
public final class TicketRepositoryProvider {
    private static TicketRepository repository;

    private TicketRepositoryProvider() {
    }

    public static synchronized TicketRepository get() {
        if (repository == null) {
            repository = new InMemoryTicketRepository(
                    SampleTickets.create(System.currentTimeMillis()));
        }
        return repository;
    }

    /** For tests, or to install the Firestore repository later. */
    public static synchronized void set(TicketRepository newRepository) {
        repository = newRepository;
    }
}
