package com.aquatriage.module2_priority;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Indexed binary heap of tickets (PRD Module 2: "Implement priority queue data structure").
 *
 * <p>The ticket that comes first in the comparator sits at the root. A map from ticket ID to
 * heap index lets {@link #update(Ticket)} and {@link #remove(String)} find a ticket in O(1)
 * and re-balance in O(log n), which {@code java.util.PriorityQueue} cannot do (its
 * {@code remove(Object)} is O(n)). This matters because every Me Too or status change alters
 * a ticket that is already in the queue.</p>
 *
 * <table>
 *     <caption>Complexity</caption>
 *     <tr><td>add / poll / update / remove</td><td>O(log n)</td></tr>
 *     <tr><td>peek / contains / size</td><td>O(1)</td></tr>
 *     <tr><td>toSortedList</td><td>O(n log n), queue unchanged</td></tr>
 * </table>
 *
 * <p>Not thread-safe: use it from one thread (the UI thread in this app).</p>
 */
public final class TicketPriorityQueue {
    private final Comparator<Ticket> order;
    private final List<Ticket> heap = new ArrayList<>();
    private final Map<String, Integer> indexById = new HashMap<>();

    /** Uses the admin queue order from {@link PriorityCalculator#QUEUE_ORDER}. */
    public TicketPriorityQueue() {
        this(PriorityCalculator.QUEUE_ORDER);
    }

    public TicketPriorityQueue(Comparator<Ticket> order) {
        this.order = Objects.requireNonNull(order, "order");
    }

    public static TicketPriorityQueue of(Iterable<Ticket> tickets) {
        TicketPriorityQueue queue = new TicketPriorityQueue();
        for (Ticket ticket : tickets) {
            queue.add(ticket);
        }
        return queue;
    }

    public int size() {
        return heap.size();
    }

    public boolean isEmpty() {
        return heap.isEmpty();
    }

    public boolean contains(String ticketId) {
        return indexById.containsKey(ticketId);
    }

    /** Adds a new ticket. Use {@link #update(Ticket)} for a ticket already in the queue. */
    public void add(Ticket ticket) {
        Objects.requireNonNull(ticket, "ticket");
        if (contains(ticket.getId())) {
            throw new IllegalArgumentException("Ticket already queued: " + ticket.getId());
        }
        heap.add(ticket);
        int index = heap.size() - 1;
        indexById.put(ticket.getId(), index);
        siftUp(index);
    }

    /** Most urgent ticket without removing it. */
    public Ticket peek() {
        if (heap.isEmpty()) {
            throw new NoSuchElementException("Queue is empty.");
        }
        return heap.get(0);
    }

    /** Removes and returns the most urgent ticket. */
    public Ticket poll() {
        if (heap.isEmpty()) {
            throw new NoSuchElementException("Queue is empty.");
        }
        return removeAt(0);
    }

    /**
     * Replaces the queued ticket with the same ID (e.g. after a Me Too or status change)
     * and moves it to its new position.
     */
    public void update(Ticket ticket) {
        Objects.requireNonNull(ticket, "ticket");
        Integer index = indexById.get(ticket.getId());
        if (index == null) {
            throw new NoSuchElementException("Ticket not queued: " + ticket.getId());
        }
        heap.set(index, ticket);
        siftUp(index);
        siftDown(indexById.get(ticket.getId()));
    }

    /** Removes a ticket by ID (e.g. when it is resolved). Returns null if absent. */
    public Ticket remove(String ticketId) {
        Integer index = indexById.get(ticketId);
        return index == null ? null : removeAt(index);
    }

    /** All tickets from most to least urgent. The queue itself is not changed. */
    public List<Ticket> toSortedList() {
        TicketPriorityQueue copy = new TicketPriorityQueue(order);
        copy.heap.addAll(heap);
        copy.indexById.putAll(indexById);
        List<Ticket> sorted = new ArrayList<>(heap.size());
        while (!copy.isEmpty()) {
            sorted.add(copy.poll());
        }
        return sorted;
    }

    private Ticket removeAt(int index) {
        Ticket removed = heap.get(index);
        int lastIndex = heap.size() - 1;
        if (index != lastIndex) {
            swap(index, lastIndex);
        }
        heap.remove(lastIndex);
        indexById.remove(removed.getId());
        if (index < heap.size()) {
            // The last ticket now sits at `index`; it may need to move either way.
            String movedId = heap.get(index).getId();
            siftUp(index);
            siftDown(indexById.get(movedId));
        }
        return removed;
    }

    private void siftUp(int index) {
        while (index > 0) {
            int parent = (index - 1) / 2;
            if (order.compare(heap.get(index), heap.get(parent)) >= 0) {
                return;
            }
            swap(index, parent);
            index = parent;
        }
    }

    private void siftDown(int index) {
        int size = heap.size();
        while (true) {
            int left = 2 * index + 1;
            int right = left + 1;
            int first = index;
            if (left < size && order.compare(heap.get(left), heap.get(first)) < 0) {
                first = left;
            }
            if (right < size && order.compare(heap.get(right), heap.get(first)) < 0) {
                first = right;
            }
            if (first == index) {
                return;
            }
            swap(index, first);
            index = first;
        }
    }

    private void swap(int i, int j) {
        Ticket a = heap.get(i);
        Ticket b = heap.get(j);
        heap.set(i, b);
        heap.set(j, a);
        indexById.put(b.getId(), i);
        indexById.put(a.getId(), j);
    }
}
