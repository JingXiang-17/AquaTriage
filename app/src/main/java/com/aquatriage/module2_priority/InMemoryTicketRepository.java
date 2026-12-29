package com.aquatriage.module2_priority;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Stand-in repository until Module 1 and Firebase exist. Data lives in memory only and is
 * lost when the app process ends. Callbacks run immediately on the calling thread.
 */
public final class InMemoryTicketRepository implements TicketRepository {
    private final Map<String, Ticket> ticketsById = new LinkedHashMap<>();

    public InMemoryTicketRepository(Collection<Ticket> initialTickets) {
        for (Ticket ticket : initialTickets) {
            ticketsById.put(ticket.getId(), ticket);
        }
    }

    /** Adds or replaces a ticket (stands in for Module 1 submitting a report). */
    public synchronized void save(Ticket ticket) {
        ticketsById.put(ticket.getId(), ticket);
    }

    /** Drops the queue ticket linked to a withdrawn report (no longer active). */
    public synchronized void removeByReportId(String reportId) {
        ticketsById.values().removeIf(
                ticket -> reportId.equals(ticket.getReportId()));
    }

    @Override
    public void getActiveTickets(Callback<List<Ticket>> callback) {
        List<Ticket> active = new ArrayList<>();
        synchronized (this) {
            for (Ticket ticket : ticketsById.values()) {
                if (ticket.isActive()) {
                    active.add(ticket);
                }
            }
        }
        callback.onSuccess(active);
    }

    @Override
    public void getActiveTicketsAtLocation(String locationId, Callback<List<Ticket>> callback) {
        List<Ticket> matching = new ArrayList<>();
        synchronized (this) {
            for (Ticket ticket : ticketsById.values()) {
                if (ticket.isActive() && ticket.getLocationId().equals(locationId)) {
                    matching.add(ticket);
                }
            }
        }
        callback.onSuccess(matching);
    }

    @Override
    public void getTicket(String ticketId, Callback<Ticket> callback) {
        Ticket ticket;
        synchronized (this) {
            ticket = ticketsById.get(ticketId);
        }
        callback.onSuccess(ticket);
    }

    @Override
    public void recordMeToo(String ticketId, String userId, Callback<MeTooResult> callback) {
        MeTooResult result;
        synchronized (this) {
            Ticket ticket = ticketsById.get(ticketId);
            if (ticket == null) {
                callback.onError(new NoSuchElementException("Ticket not found: " + ticketId));
                return;
            }
            result = MeTooResult.apply(ticket, userId);
            if (result.isRecorded()) {
                ticketsById.put(ticketId, result.getTicket());
            }
        }
        callback.onSuccess(result);
    }
}
