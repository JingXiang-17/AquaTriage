package com.aquatriage.module2_priority;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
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
    private ListenerRegistration registration;
    private String department = "";
    private List<DefectReport> currentReports = Collections.emptyList();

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

        if (requireActivity() instanceof MainActivity) {
            department = ((MainActivity) requireActivity()).getAdminDepartment().trim();
        }
        adapter = new QueueTicketAdapter(this::openReport);
        RecyclerView list = view.findViewById(R.id.priority_queue_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        statusChips.setOnCheckedStateChangeListener((group, ids) -> renderReports());
        currentReports = demoReports();
        renderReports();

        if (department.isEmpty()) {
            loading.setVisibility(View.GONE);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        if (department.isEmpty() || registration != null) return;
        loading.setVisibility(View.VISIBLE);
        emptyText.setVisibility(View.GONE);
        registration = repository.observeDepartmentReports(department,
                new CaseTrackingRepository.ReportsListener() {
                    @Override public void onReportsUpdated(@NonNull List<DefectReport> reports) {
                        if (!isAdded() || getView() == null || isRemoving()) return;
                        loading.setVisibility(View.GONE);
                        currentReports = new ArrayList<>(reports);
                        for (DefectReport demo : demoReports()) {
                            currentReports.add(demo);
                        }
                        renderReports();
                    }

                    @Override public void onError(@NonNull Exception error) {
                        if (!isAdded() || getView() == null || isRemoving()) return;
                        loading.setVisibility(View.GONE);
                        adapter.submitList(Collections.emptyList());
                        showEmptyState(error instanceof IllegalArgumentException
                                ? getString(R.string.admin_queue_no_department)
                                : getString(R.string.admin_queue_load_failed));
                        View root = getView();
                        if (root != null && !(error instanceof IllegalArgumentException)) {
                            Snackbar.make(root, R.string.admin_queue_load_failed, Snackbar.LENGTH_LONG).show();
                        }
                    }
                });
    }

    @Override
    public void onStop() {
        if (registration != null) {
            registration.remove();
            registration = null;
        }
        super.onStop();
    }

    private void renderReports() {
        if (!isAdded() || getView() == null) return;
        List<DefectReport> active = new ArrayList<>();
        List<DefectReport> resolved = new ArrayList<>();
        double activeLitres = 0d;
        double resolvedLitres = 0d;
        for (DefectReport report : currentReports) {
            if (report == null) continue;
            TicketStatus status = report.getTicketStatus();
            double litres = Math.max(0d, report.getEstimatedLitresPerDay());
            if (status == TicketStatus.RESOLVED) {
                resolved.add(report);
                resolvedLitres += litres;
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

        boolean showResolved = statusChips.getCheckedChipId() == R.id.priority_chip_status_resolved;
        List<DefectReport> shown = showResolved ? resolved : priorityOrder(active);
        if (showResolved) {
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
