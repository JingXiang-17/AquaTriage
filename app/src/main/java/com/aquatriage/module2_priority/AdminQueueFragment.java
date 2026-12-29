package com.aquatriage.module2_priority;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.General_Module.ui.MainActivity;
import com.aquatriage.R;
import com.aquatriage.module3_tracking.data.repository.CaseTrackingRepository;
import com.aquatriage.module3_tracking.model.DefectReport;
import com.aquatriage.module3_tracking.model.TicketStatus;
import com.aquatriage.module3_tracking.ui.tracking.ReportDetailActivity;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.PriorityQueue;

/** Live Admin queue using the Firestore role's assigned department. */
public final class AdminQueueFragment extends Fragment {
    private static final long SHIMMER_DELAY_MS = 120L;

    private CaseTrackingRepository repository;
    private QueueTicketAdapter adapter;
    private ChipGroup statusChips;
    private TextView countText;
    private TextView emptyText;
    private TextView activeCount;
    private TextView activeLoss;
    private TextView resolvedCount;
    private TextView savedLoss;
    private ProgressBar loading;
    private android.view.ViewGroup shimmer;
    private androidx.recyclerview.widget.RecyclerView queueList;
    private ListenerRegistration registration;
    private String department = "";
    private List<DefectReport> currentReports = Collections.emptyList();
    private boolean waitingForInitialData = true;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingShimmer;

    public AdminQueueFragment() {
        super(R.layout.m2_fragment_admin_queue);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repository = CaseTrackingRepository.getInstance(requireContext());
        statusChips = view.findViewById(R.id.priority_status_chips);
        countText = view.findViewById(R.id.priority_queue_count);
        emptyText = view.findViewById(R.id.priority_queue_empty);
        activeCount = view.findViewById(R.id.priority_summary_active_count);
        activeLoss = view.findViewById(R.id.priority_summary_active_loss);
        resolvedCount = view.findViewById(R.id.priority_summary_resolved_count);
        savedLoss = view.findViewById(R.id.priority_summary_saved_loss);
        loading = view.findViewById(R.id.priority_queue_loading);
        shimmer = view.findViewById(R.id.priority_queue_shimmer);

        if (requireActivity() instanceof MainActivity) {
            department = ((MainActivity) requireActivity()).getAdminDepartment().trim();
        }
        adapter = new QueueTicketAdapter(this::openReport,
                new QueueTicketAdapter.OnTicketActionListener() {
                    @Override public void onApprove(@NonNull com.aquatriage.module3_tracking.model.DefectReport report) {
                        decide(report, true, null);
                    }

                    @Override public void onReject(@NonNull com.aquatriage.module3_tracking.model.DefectReport report) {
                        showRejectDialog(report);
                    }

                    @Override public void onStatusChange(@NonNull com.aquatriage.module3_tracking.model.DefectReport report) {
                        showStatusDialog(report);
                    }

                    @Override public void onClearRejected(@NonNull com.aquatriage.module3_tracking.model.DefectReport report) {
                        clearRejected(report);
                    }
                });
        queueList = view.findViewById(R.id.priority_queue_list);
        queueList.setLayoutManager(new LinearLayoutManager(requireContext()));
        queueList.setAdapter(adapter);
        statusChips.setOnCheckedStateChangeListener((group, ids) -> renderReports());
    }

    @Override
    public void onStart() {
        super.onStart();
        // Re-subscribe on every entry: a Firestore stream can die (network drop,
        // UNAVAILABLE) while the tab is hidden, and the old code skipped
        // re-subscribing whenever a stale registration lingered, leaving the
        // queue permanently empty until the fragment was recreated.
        setLoadingStarted();
        if (department.isEmpty()) {
            // Super-admin: no department assigned -> see every report
            registration = repository.observeAllReports(makeListener());
        } else {
            registration = repository.observeDepartmentReports(department, makeListener());
        }
    }

    private CaseTrackingRepository.ReportsListener makeListener() {
        return new CaseTrackingRepository.ReportsListener() {
                    @Override public void onReportsUpdated(@NonNull List<DefectReport> reports) {
                        if (!isAdded() || getView() == null || isRemoving()) return;
                        setLoadingDone();
                        currentReports = new ArrayList<>(reports);
                        for (DefectReport demo : demoReports()) {
                            currentReports.add(demo);
                        }
                        renderReports();
                    }

                    @Override public void onError(@NonNull Exception error) {
                        if (!isAdded() || getView() == null || isRemoving()) return;
                        setLoadingDone();
                        // Never blank: fall back to demo tickets while sync retries
                        currentReports = new ArrayList<>(demoReports());
                        renderReports();
                        if (error instanceof IllegalArgumentException) {
                            showEmptyState(getString(R.string.admin_queue_no_department));
                        } else {
                            View root = getView();
                            if (root != null) {
                                Snackbar.make(root, R.string.admin_queue_load_failed,
                                        Snackbar.LENGTH_LONG).show();
                            }
                        }
                        // Drop the dead registration so the next onStart retries
                        if (registration != null) {
                            registration.remove();
                            registration = null;
                        }
                    }
                };
    }

    @Override
    public void onStop() {
        cancelPendingShimmer();
        if (registration != null) {
            registration.remove();
            registration = null;
        }
        super.onStop();
    }

    private void renderReports() {
        if (!isAdded() || getView() == null || waitingForInitialData) return;
        List<DefectReport> active = new ArrayList<>();
        List<DefectReport> resolved = new ArrayList<>();
        List<DefectReport> rejected = new ArrayList<>();
        double activeLitres = 0d;
        double resolvedLitres = 0d;
        for (DefectReport report : currentReports) {
            if (report == null) continue;
            TicketStatus status = report.getTicketStatus();
            double litres = Math.max(0d, report.getEstimatedLitresPerDay());
            if (status == TicketStatus.RESOLVED) {
                resolved.add(report);
                resolvedLitres += litres;
            } else if (status == TicketStatus.REJECTED) {
                // Rejected tickets live only under the Rejected chip
                rejected.add(report);
            } else if (status != TicketStatus.PENDING_SYNC) {
                // REOPENED is active, including the second "Not Fixed" vote path.
                active.add(report);
                activeLitres += litres;
            }
        }
        activeCount.setText(getString(R.string.admin_queue_active_count, active.size()));
        activeLoss.setText(getString(R.string.admin_queue_active_loss, format(activeLitres)));
        resolvedCount.setText(getString(R.string.admin_queue_resolved_count, resolved.size()));
        savedLoss.setText(getString(R.string.admin_queue_saved_loss, format(resolvedLitres)));

        int checkedChip = statusChips.getCheckedChipId();
        boolean showResolved = checkedChip == R.id.priority_chip_status_resolved;
        boolean showRejected = checkedChip == R.id.priority_chip_status_rejected;
        List<DefectReport> shown = showResolved ? resolved : priorityOrder(active);
        if (showRejected) {
            rejected.sort(Comparator.comparingLong(DefectReport::getCreatedAt).reversed());
            shown = rejected;
            countText.setText(getString(R.string.admin_queue_rejected_rows, shown.size()));
            emptyText.setText(R.string.admin_queue_active_empty);
        } else if (showResolved) {
            shown.sort(Comparator.comparingLong(DefectReport::getCreatedAt).reversed());
            countText.setText(getString(R.string.admin_queue_resolved_rows, shown.size()));
            emptyText.setText(R.string.admin_queue_resolved_empty);
        } else {
            countText.setText(getString(R.string.admin_queue_active_rows, shown.size()));
            emptyText.setText(R.string.admin_queue_active_empty);
        }
        adapter.submitList(shown);
        emptyText.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /** Shimmer skeleton over the whole list area while the live listener loads. */
    private void setLoadingStarted() {
        waitingForInitialData = true;
        cancelPendingShimmer();
        loading.setVisibility(View.GONE);
        if (queueList != null) queueList.setVisibility(View.VISIBLE);
        if (shimmer != null) shimmer.setVisibility(View.GONE);
        emptyText.setVisibility(View.GONE);
        countText.setText(R.string.admin_queue_loading_rows);
        activeCount.setText(R.string.admin_queue_active_count_loading);
        activeLoss.setText(R.string.admin_queue_active_loss_loading);
        resolvedCount.setText(R.string.admin_queue_resolved_count_loading);
        savedLoss.setText(R.string.admin_queue_saved_loss_loading);
        pendingShimmer = () -> {
            pendingShimmer = null;
            if (!waitingForInitialData || !isAdded() || getView() == null
                    || !getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
                return;
            }
            if (queueList != null) queueList.setVisibility(View.GONE);
            if (shimmer != null) shimmer.setVisibility(View.VISIBLE);
        };
        mainHandler.postDelayed(pendingShimmer, SHIMMER_DELAY_MS);
    }

    /** Shows the list as soon as data or a terminal error arrives. */
    private void setLoadingDone() {
        waitingForInitialData = false;
        cancelPendingShimmer();
        loading.setVisibility(View.GONE);
        if (shimmer != null) shimmer.setVisibility(View.GONE);
        if (queueList != null) queueList.setVisibility(View.VISIBLE);
    }

    private void cancelPendingShimmer() {
        if (pendingShimmer != null) {
            mainHandler.removeCallbacks(pendingShimmer);
            pendingShimmer = null;
        }
    }

    private static List<DefectReport> demoReports() {
        List<DefectReport> demos = new ArrayList<>();
        demos.add(demo("demo-1", "FSKTM", "Block A", "Lecture Room 2", "Dripping Tap", "JPPHB", 1200, TicketStatus.PENDING, 3, 1000));
        demos.add(demo("demo-2", "Faculty of Science", "Chemistry Building", "Level 1 Lab", "Pipe Leak", "Faculty Facilities", 3400, TicketStatus.VERIFIED, 1, 2000));
        demos.add(demo("demo-3", "KK12", "Residential Block", "Level 2", "Running Toilet", "Kolej Kediaman", 5200, TicketStatus.IN_PROGRESS, 5, 3000));
        demos.add(demo("demo-4", "FSKTM", "Block B", "Room 314", "Water Dispenser", "JPPHB", 0, TicketStatus.REOPENED, 2, 4000));
        demos.add(demo("demo-5", "KK10", "Dining Hall", "Kitchen", "Drain Leak", "Kolej Kediaman", 800, TicketStatus.RESOLVED, 0, 5000));
        return demos;
    }

    private static DefectReport demo(String id, String faculty, String building, String room,
                                     String category, String department, double litres,
                                     TicketStatus status, int meToo, long createdAt) {
        DefectReport report = new DefectReport();
        report.setReportId(id);
        report.setFaculty(faculty);
        report.setBuilding(building);
        report.setRoom(room);
        report.setFaultCategory(category);
        report.setReceivingDepartment(department);
        report.setEstimatedLitresPerDay(litres);
        report.setStatus(status.getValue());
        report.setMeTooCount(meToo);
        report.setCreatedAt(createdAt);
        report.setDescription("Sample demonstration ticket for the Admin queue.");
        report.setDemo(true);
        return report;
    }

    private static List<DefectReport> priorityOrder(List<DefectReport> active) {
        PriorityQueue<DefectReport> queue = new PriorityQueue<>((left, right) -> {
            int scoreOrder = Double.compare(score(right), score(left));
            if (scoreOrder != 0) return scoreOrder;
            return Long.compare(left.getCreatedAt(), right.getCreatedAt());
        });
        queue.addAll(active);
        List<DefectReport> sorted = new ArrayList<>(active.size());
        while (!queue.isEmpty()) sorted.add(queue.poll());
        return sorted;
    }

    private static double score(@NonNull DefectReport report) {
        return Math.max(0d, report.getEstimatedLitresPerDay()) + Math.max(0, report.getMeTooCount());
    }

    private static String format(double value) {
        NumberFormat number = NumberFormat.getNumberInstance(Locale.getDefault());
        number.setMaximumFractionDigits(1);
        return number.format(value);
    }

    /** Approve or reject straight from the queue row (real reports only). */
    private void decide(@NonNull DefectReport report, boolean approve,
                        @Nullable String reason) {
        String id = report.getReportId();
        if (TextUtils.isEmpty(id) || report.isDemo() || !isAdded()) return;
        CaseTrackingRepository repo = CaseTrackingRepository.getInstance(requireContext());
        CaseTrackingRepository.OperationCallback callback =
                new CaseTrackingRepository.OperationCallback() {
                    @Override public void onSuccess() {
                        if (isAdded()) {
                            Snackbar.make(requireView(), approve
                                            ? getString(R.string.admin_approved)
                                            : getString(R.string.admin_rejected),
                                    Snackbar.LENGTH_SHORT).show();
                        }
                    }

                    @Override public void onError(@NonNull Exception error) {
                        if (isAdded()) {
                            Snackbar.make(requireView(), getString(R.string.admin_status_failed,
                                    String.valueOf(error.getMessage())), Snackbar.LENGTH_LONG).show();
                        }
                    }
                };
        if (approve) {
            repo.approveReport(id, callback);
        } else {
            repo.rejectReport(id, reason, callback);
        }
    }

    /** Rejection requires a written reason shown to the reporting student. */
    private void showRejectDialog(@NonNull DefectReport report) {
        if (!isAdded()) return;
        android.widget.EditText input = new android.widget.EditText(requireContext());
        input.setHint(R.string.admin_reject_reason_hint);
        input.setMinLines(2);
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.admin_reject_title)
                .setMessage(R.string.admin_reject_message)
                .setView(input)
                .setPositiveButton(R.string.admin_reject, (dialog, which) -> {
                    String reason = input.getText().toString().trim();
                    if (reason.isEmpty()) {
                        Snackbar.make(requireView(), R.string.admin_reject_reason_required,
                                Snackbar.LENGTH_LONG).show();
                        return;
                    }
                    decide(report, false, reason);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Admin-side clear of a rejected ticket (student's view is unaffected). */
    private void clearRejected(@NonNull DefectReport report) {
        String id = report.getReportId();
        if (TextUtils.isEmpty(id) || report.isDemo() || !isAdded()) return;
        CaseTrackingRepository.getInstance(requireContext()).clearRejectedTicket(
                id, true, new CaseTrackingRepository.OperationCallback() {
                    @Override public void onSuccess() {
                        if (isAdded()) {
                            Snackbar.make(requireView(), R.string.admin_rejected_cleared,
                                    Snackbar.LENGTH_SHORT).show();
                        }
                    }

                    @Override public void onError(@NonNull Exception error) {
                        if (isAdded()) {
                            Snackbar.make(requireView(), getString(R.string.admin_status_failed,
                                    String.valueOf(error.getMessage())), Snackbar.LENGTH_LONG).show();
                        }
                    }
                });
    }

    /** Status transitions other than approve/reject/resolve. */
    private void showStatusDialog(@NonNull DefectReport report) {
        if (!isAdded()) return;
        TicketStatus current = report.getTicketStatus();
        TicketStatus[] options = {TicketStatus.PENDING, TicketStatus.IN_PROGRESS,
                TicketStatus.REOPENED};
        java.util.List<TicketStatus> allowed = new java.util.ArrayList<>();
        java.util.List<String> labels = new java.util.ArrayList<>();
        for (TicketStatus option : options) {
            if (option != current) {
                allowed.add(option);
                labels.add(option.name().replace('_', ' '));
            }
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.admin_change_status)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    String id = report.getReportId();
                    if (TextUtils.isEmpty(id) || report.isDemo() || !isAdded()) return;
                    CaseTrackingRepository.getInstance(requireContext()).setReportStatus(
                            id, allowed.get(which),
                            new CaseTrackingRepository.OperationCallback() {
                                @Override public void onSuccess() {
                                    if (isAdded()) {
                                        Snackbar.make(requireView(),
                                                getString(R.string.admin_status_updated,
                                                        allowed.get(which).name()
                                                                .replace('_', ' ')),
                                                Snackbar.LENGTH_SHORT).show();
                                    }
                                }

                                @Override public void onError(@NonNull Exception error) {
                                    if (isAdded()) {
                                        Snackbar.make(requireView(),
                                                getString(R.string.admin_status_failed,
                                                        String.valueOf(error.getMessage())),
                                                Snackbar.LENGTH_LONG).show();
                                    }
                                }
                            });
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void openReport(@NonNull DefectReport report) {
        String id = report.getReportId();
        if (TextUtils.isEmpty(id) || !isAdded() || isRemoving()) return;
        Context context = getContext();
        if (context == null) return;
        if (report.isDemo()) {
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(context)
                    .setTitle(report.getDisplayLocation())
                    .setMessage(getString(R.string.admin_demo_ticket_preview,
                            report.getFaultCategory(), report.getTicketStatus().getDisplayLabel(),
                            report.getEstimatedLitresPerDay(), report.getMeTooCount()))
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        startActivity(ReportDetailActivity.createIntent(context, id));
    }

    private void showEmptyState(@NonNull String message) {
        emptyText.setText(message);
        emptyText.setVisibility(View.VISIBLE);
        countText.setText("");
    }
}
