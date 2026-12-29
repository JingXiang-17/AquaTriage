package com.aquatriage.module2_priority;

import androidx.annotation.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable defect ticket as Module 2 sees it.
 *
 * <p>DRAFT SHARED MODEL: Module 1 creates tickets and Module 3 changes their status, so
 * these fields must be agreed with both teams. Once agreed, move this class to
 * {@code com.aquatriage.core}.</p>
 *
 * <p>Me Too votes are stored as a set of user IDs, not just a counter, so the same user
 * cannot upvote twice. {@link #getMeTooCount()} is derived from that set.</p>
 */
public final class Ticket {
    private final String id;
    private final String locationId;
    private final String locationLabel;
    private final String category;
    private final int litresPerDay;
    private final Department department;
    private final TicketStatus status;
    private final String reporterId;
    private final long createdAtMillis;
    private final Set<String> meTooUserIds;
    private final int meTooCount;
    @Nullable
    private final String reportId;

    public Ticket(String id,
                  String locationId,
                  String locationLabel,
                  String category,
                  int litresPerDay,
                  Department department,
                  TicketStatus status,
                  String reporterId,
                  long createdAtMillis,
                  Collection<String> meTooUserIds) {
        this(id, locationId, locationLabel, category, litresPerDay, department, status,
                reporterId, createdAtMillis, meTooUserIds, null);
    }

    /**
     * Full constructor: {@code reportId} links a ticket to the module 3 Firestore
     * report that created it (null for demo/sample tickets with no backing report).
     */
    public Ticket(String id,
                  String locationId,
                  String locationLabel,
                  String category,
                  int litresPerDay,
                  Department department,
                  TicketStatus status,
                  String reporterId,
                  long createdAtMillis,
                  Collection<String> meTooUserIds,
                  @Nullable String reportId) {
        this(id, locationId, locationLabel, category, litresPerDay, department, status,
                reporterId, createdAtMillis, meTooUserIds, reportId,
                meTooUserIds == null ? 0 : meTooUserIds.size());
    }

    public Ticket(String id,
                  String locationId,
                  String locationLabel,
                  String category,
                  int litresPerDay,
                  Department department,
                  TicketStatus status,
                  String reporterId,
                  long createdAtMillis,
                  Collection<String> meTooUserIds,
                  @Nullable String reportId,
                  int meTooCount) {
        this.id = requireText(id, "id");
        this.locationId = requireText(locationId, "locationId");
        this.locationLabel = requireText(locationLabel, "locationLabel");
        this.category = requireText(category, "category");
        if (litresPerDay < 0) {
            throw new IllegalArgumentException("litresPerDay must be 0 or more.");
        }
        this.litresPerDay = litresPerDay;
        this.department = Objects.requireNonNull(department, "department");
        this.status = Objects.requireNonNull(status, "status");
        this.reporterId = requireText(reporterId, "reporterId");
        this.createdAtMillis = createdAtMillis;
        Set<String> voters = new LinkedHashSet<>();
        if (meTooUserIds != null) {
            for (String voter : meTooUserIds) {
                voters.add(requireText(voter, "meTooUserId"));
            }
        }
        this.meTooUserIds = Collections.unmodifiableSet(voters);
        if (meTooCount < 0) {
            throw new IllegalArgumentException("meTooCount must be 0 or more.");
        }
        this.meTooCount = Math.max(meTooCount, voters.size());
        this.reportId = reportId;
    }

    public String getId() {
        return id;
    }

    public String getLocationId() {
        return locationId;
    }

    public String getLocationLabel() {
        return locationLabel;
    }

    public String getCategory() {
        return category;
    }

    public int getLitresPerDay() {
        return litresPerDay;
    }

    public Department getDepartment() {
        return department;
    }

    public TicketStatus getStatus() {
        return status;
    }

    public String getReporterId() {
        return reporterId;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public Set<String> getMeTooUserIds() {
        return meTooUserIds;
    }

    public int getMeTooCount() {
        return meTooCount;
    }

    /** Firestore report id backing this ticket, or null for sample tickets. */
    @Nullable
    public String getReportId() {
        return reportId;
    }

    public boolean isActive() {
        return status.isActive();
    }

    /** True if this user filed the ticket or has already tapped Me Too on it. */
    public boolean isLinkedTo(String userId) {
        return reporterId.equals(userId) || meTooUserIds.contains(userId);
    }

    /** Returns a copy with one more Me Too voter. */
    public Ticket withMeToo(String userId) {
        Set<String> voters = new LinkedHashSet<>(meTooUserIds);
        voters.add(requireText(userId, "userId"));
        return new Ticket(id, locationId, locationLabel, category, litresPerDay,
                department, status, reporterId, createdAtMillis, voters, reportId,
                Math.max(meTooCount + 1, voters.size()));
    }

    /** Returns a copy with a different status (used by Module 3 / demo data). */
    public Ticket withStatus(TicketStatus newStatus) {
        return new Ticket(id, locationId, locationLabel, category, litresPerDay,
                department, newStatus, reporterId, createdAtMillis, meTooUserIds, reportId,
                meTooCount);
    }

    private static String requireText(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be empty.");
        }
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Ticket)) {
            return false;
        }
        Ticket ticket = (Ticket) other;
        return litresPerDay == ticket.litresPerDay
                && createdAtMillis == ticket.createdAtMillis
                && id.equals(ticket.id)
                && locationId.equals(ticket.locationId)
                && locationLabel.equals(ticket.locationLabel)
                && category.equals(ticket.category)
                && department == ticket.department
                && status == ticket.status
                && reporterId.equals(ticket.reporterId)
                && meTooCount == ticket.meTooCount
                && meTooUserIds.equals(ticket.meTooUserIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, locationId, locationLabel, category, litresPerDay,
                department, status, reporterId, createdAtMillis, meTooUserIds, meTooCount);
    }

    @Override
    public String toString() {
        return "Ticket{" + id + ", " + locationId + ", " + litresPerDay + " L/day, meToo="
                + getMeTooCount() + ", " + status + "}";
    }
}
