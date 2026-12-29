package com.aquatriage.module4_gamification;

/** One entry in the AquaPoints log. */
public final class PointsTransaction {

    /** Pending = awaiting validation; Credited = counted in the balance. */
    public enum Status {
        PENDING,
        CREDITED,
        REJECTED
    }

    private final String eventId;
    private final String eventType;
    private final String description;
    private final int amount;            // positive = earned, negative = spent
    private final Status status;
    private final long timestampMillis;

    public PointsTransaction(String description, int amount, Status status, long timestampMillis) {
        this("", "", description, amount, status, timestampMillis);
    }

    public PointsTransaction(String eventId, String description, int amount, Status status,
                             long timestampMillis) {
        this(eventId, "", description, amount, status, timestampMillis);
    }

    public PointsTransaction(String eventId, String eventType, String description, int amount,
                             Status status, long timestampMillis) {
        this.eventId = eventId == null ? "" : eventId;
        this.eventType = eventType == null ? "" : eventType;
        this.description = description;
        this.amount = amount;
        this.status = status;
        this.timestampMillis = timestampMillis;
    }

    public String getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getDescription() {
        return description;
    }

    public int getAmount() {
        return amount;
    }

    public Status getStatus() {
        return status;
    }

    public long getTimestampMillis() {
        return timestampMillis;
    }
}