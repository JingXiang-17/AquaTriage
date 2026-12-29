package com.aquatriage.module2_priority;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.aquatriage.module3_tracking.data.repository.CaseTrackingRepository;
import com.aquatriage.module3_tracking.model.DefectReport;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Firestore-backed ticket store: the admin queue reflects every report from
 * every device in real time. Implements Module 2's TicketRepository interface
 * so AdminQueueFragment, duplicate checks and withdraw all read the same
 * live data without knowing it came from Firestore.
 */
public final class FirestoreTicketRepository implements TicketRepository {

    private static final String TAG = "FirestoreTicketRepo";

    private final CaseTrackingRepository reports;
    private final Map<String, Ticket> ticketsByReportId = new HashMap<>();
    private final List<Runnable> changeListeners = new ArrayList<>();
    @Nullable
    private com.google.firebase.firestore.ListenerRegistration registration;
    @Nullable
    private Integer pendingDepartmentFilterForLog; // reserved; not used

    public FirestoreTicketRepository(@NonNull Context context) {
        reports = CaseTrackingRepository.getInstance(context.getApplicationContext());
        registration = reports.observeAllReports(new CaseTrackingRepository.ReportsListener() {
            @Override
            public void onReportsUpdated(@NonNull List<DefectReport> reports) {
                synchronized (FirestoreTicketRepository.this) {
                    ticketsByReportId.clear();
                    for (DefectReport report : reports) {
                        Ticket ticket = toTicket(report);
                        if (ticket != null) {
                            ticketsByReportId.put(report.getReportId(), ticket);
                        }
                    }
                }
                List<Runnable> listeners;
                synchronized (this) {
                    listeners = new ArrayList<>(changeListeners);
                }
                for (Runnable listener : listeners) {
                    listener.run();
                }
            }

            @Override
            public void onError(@NonNull Exception error) {
                Log.w(TAG, "Live report sync failed; queue may be stale.", error);
            }
        });
    }

    /** Converts a Firestore report into a Module 2 queue ticket. */
    @Nullable
    private static Ticket toTicket(@NonNull DefectReport report) {
        if (report.getReportId() == null || report.getReportId().isEmpty()) {
            return null;
        }
        double litres = Math.max(0d, report.getEstimatedLitresPerDay());
        String locationLabel = report.getDisplayLocation();
        String category = report.getFaultCategory() == null || report.getFaultCategory().isEmpty()
                ? "Water leak" : report.getFaultCategory();
        return new Ticket(
                "T-" + report.getReportId().substring(
                        0, Math.min(8, report.getReportId().length())).toUpperCase(),
                (report.getBuilding() + "-" + report.getRoom()).trim().toUpperCase()
                        .replaceAll("\\s+", "-"),
                locationLabel,
                category,
                (int) Math.round(litres),
                departmentOf(report.getReceivingDepartment()),
                mapStatus(report.getStatus()),
                report.getReporterUid(),
                report.getCreatedAt(),
                report.getMeTooVoterUids(),
                report.getReportId(),
                report.getMeTooCount());
    }

    /** Maps the module 3 status string onto Module 2's enum by name. */
    private static TicketStatus mapStatus(@Nullable String status) {
        if (status == null || status.trim().isEmpty()) {
            return TicketStatus.PENDING;
        }
        String normalized = status.trim().toUpperCase().replace(' ', '_');
        for (TicketStatus candidate : TicketStatus.values()) {
            if (candidate.name().equals(normalized)) {
                return candidate;
            }
        }
        return TicketStatus.PENDING;
    }

    private static Department departmentOf(@Nullable String receivingDepartment) {
        if (receivingDepartment == null) return Department.JPPHB;
        String normalized = receivingDepartment.trim().toUpperCase()
                .replace(' ', '_').replace('-', '_');
        for (Department department : Department.values()) {
            if (normalized.contains(department.name())) {
                return department;
            }
        }
        return Department.JPPHB;
    }

    /** Registers a callback fired whenever the live snapshot changes. */
    public void addChangeListener(@NonNull Runnable listener) {
        synchronized (this) {
            changeListeners.add(listener);
        }
    }

    public void removeChangeListener(@NonNull Runnable listener) {
        synchronized (this) {
            changeListeners.remove(listener);
        }
    }

    @Override
    public void getActiveTickets(@NonNull Callback<List<Ticket>> callback) {
        List<Ticket> active = new ArrayList<>();
        synchronized (this) {
            for (Ticket ticket : ticketsByReportId.values()) {
                if (ticket.isActive()) {
                    active.add(ticket);
                }
            }
        }
        active.sort((a, b) -> Long.compare(b.getCreatedAtMillis(), a.getCreatedAtMillis()));
        callback.onSuccess(active);
    }

    @Override
    public void getActiveTicketsAtLocation(@NonNull String locationId,
                                           @NonNull Callback<List<Ticket>> callback) {
        List<Ticket> matching = new ArrayList<>();
        synchronized (this) {
            for (Ticket ticket : ticketsByReportId.values()) {
                if (ticket.isActive() && ticket.getLocationId().equals(locationId)) {
                    matching.add(ticket);
                }
            }
        }
        callback.onSuccess(matching);
    }

    @Override
    public void getTicket(@NonNull String ticketId, @NonNull Callback<Ticket> callback) {
        Ticket found = null;
        synchronized (this) {
            for (Ticket ticket : ticketsByReportId.values()) {
                if (ticket.getId().equals(ticketId)) {
                    found = ticket;
                    break;
                }
            }
        }
        callback.onSuccess(found);
    }

    @Override
    public void recordMeToo(@NonNull String ticketId, @NonNull String userId,
                            @NonNull Callback<MeTooResult> callback) {
        Ticket selected = null;
        synchronized (this) {
            for (Ticket ticket : ticketsByReportId.values()) {
                if (ticket.getId().equals(ticketId)) {
                    selected = ticket;
                    break;
                }
            }
        }
        if (selected == null || selected.getReportId() == null) {
            callback.onError(new IllegalStateException(
                    "This report is no longer available for Me Too."));
            return;
        }

        Ticket ticket = selected;
        reports.recordMeToo(ticket.getReportId(), userId,
                new CaseTrackingRepository.MeTooCallback() {
                    @Override
                    public void onComplete(
                            @NonNull CaseTrackingRepository.MeTooOutcome outcome) {
                        MeTooResult.Outcome result;
                        switch (outcome) {
                            case RECORDED:
                                result = MeTooResult.Outcome.RECORDED;
                                break;
                            case ALREADY_VOTED:
                                result = MeTooResult.Outcome.ALREADY_VOTED;
                                break;
                            case OWN_REPORT:
                                result = MeTooResult.Outcome.OWN_REPORT;
                                break;
                            default:
                                result = MeTooResult.Outcome.TICKET_CLOSED;
                                break;
                        }
                        Ticket updated = outcome == CaseTrackingRepository.MeTooOutcome.RECORDED
                                ? ticket.withMeToo(userId) : ticket;
                        callback.onSuccess(MeTooResult.fromOutcome(result, updated));
                    }

                    @Override
                    public void onError(@NonNull Exception error) {
                        callback.onError(error);
                    }
                });
    }

    /** Withdraw path: the report doc is deleted; the snapshot refreshes the map. */
    @Override
    public void removeByReportId(@NonNull String reportId) {
        synchronized (this) {
            ticketsByReportId.remove(reportId);
        }
    }

    @Nullable
    public com.google.firebase.firestore.ListenerRegistration getRegistration() {
        return registration;
    }
}
