package com.aquatriage.module4_gamification;

/** One entry in the AquaPoints log. */
public final class PointsTransaction {

    /** Pending = awaiting validation; Credited = counted in the balance. */
    public enum Status {
        PENDING,
        CREDITED
    }

    private final String description;
    private final int amount;            // positive = earned, negative = spent
    private final Status status;
    private final long timestampMillis;

    public PointsTransaction(String description, int amount, Status status, long timestampMillis) {
        this.description = description;
        this.amount = amount;
        this.status = status;
        this.timestampMillis = timestampMillis;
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