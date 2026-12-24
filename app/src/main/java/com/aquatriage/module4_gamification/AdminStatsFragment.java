package com.aquatriage.module4_gamification;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.General_Module.auth.FirebaseSession;
import com.aquatriage.R;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Admin shell "Stats" tab (NAVIGATION.md §6.1). */
public class AdminStatsFragment extends Fragment {

    public AdminStatsFragment() {
        super(R.layout.m4_fragment_admin_stats);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Sample data first, so the screen is never empty; real reports replace it when they load.
        showData(view, CampusStats.fromBreakdown(M4FakeData.createBreakdown(), M4FakeData.LITRES_SAVED),
                M4FakeData.createDepartments(), -1);
        loadReports();
    }

    /** Reads every report, the same source as the Dashboard, so both screens agree. */
    private void loadReports() {
        if (FirebaseSession.currentUid() == null) {
            return; // not signed in to Firebase; keep the sample data
        }
        FirebaseFirestore.getInstance().collection("reports")
                .get()
                .addOnSuccessListener(snapshot -> {
                    View view = getView();
                    if (view == null || snapshot.isEmpty()) {
                        return; // screen closed, or no reports yet: keep the sample data
                    }
                    List<ReportSummary> reports = new ArrayList<>();
                    for (DocumentSnapshot report : snapshot.getDocuments()) {
                        reports.add(ReportReader.toSummary(report, getString(R.string.rewards_log_water_fault)));
                    }
                    CampusStats stats = CampusStats.fromBreakdown(
                            ReportStats.byFaculty(reports, getString(R.string.dashboard_faculty_unknown)),
                            ReportStats.litresSavedPerDay(reports));
                    List<DepartmentStats> departments = ReportStats.byDepartment(reports,
                            Arrays.asList(getResources().getStringArray(R.array.receiving_departments)),
                            getString(R.string.dashboard_faculty_unknown));
                    showData(view, stats, departments, reports.size());
                });
    }

    /** reportCount is -1 for sample data, otherwise the number of real reports. */
    private void showData(View view, CampusStats stats, List<DepartmentStats> departments, int reportCount) {
        // KPI cards
        TextView lostValue = view.findViewById(R.id.m4_admin_lost_value);
        TextView savedValue = view.findViewById(R.id.m4_admin_saved_value);
        TextView turnaroundValue = view.findViewById(R.id.m4_admin_turnaround_value);
        lostValue.setText(getString(R.string.dashboard_kpi_lost_value, stats.getLitresLostPerDay()));
        savedValue.setText(getString(reportCount < 0
                ? R.string.dashboard_kpi_saved_value
                : R.string.dashboard_kpi_lost_value, stats.getLitresSaved())); // real data is per day
        turnaroundValue.setText(getString(R.string.admin_stats_turnaround_value,
                RepairTimeCalculator.averageRepairDays(departments)));

        TextView source = view.findViewById(R.id.m4_admin_source);
        source.setText(reportCount < 0
                ? getString(R.string.dashboard_source_sample)
                : getResources().getQuantityString(R.plurals.dashboard_source_live, reportCount, reportCount));

        // Department leaderboard (reuses LeaderboardEntry and LeaderboardAdapter)
        List<LeaderboardEntry> entries = new ArrayList<>();
        for (DepartmentStats d : departments) {
            String subtitle = getString(R.string.admin_stats_dept_subtitle, d.getAvgRepairDays());
            entries.add(new LeaderboardEntry(d.getName(), subtitle, d.getResolvedTickets(), d.isMine()));
        }
        entries.sort((a, b) -> Integer.compare(b.getPoints(), a.getPoints())); // most resolved first

        RecyclerView list = view.findViewById(R.id.m4_admin_leaderboard);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        LeaderboardAdapter adapter = new LeaderboardAdapter(R.string.admin_stats_resolved_value);
        list.setAdapter(adapter);
        adapter.setEntries(entries);
    }
}