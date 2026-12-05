package com.aquatriage.module4_gamification;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;

import java.util.ArrayList;
import java.util.List;

/** Admin shell "Stats" tab (NAVIGATION.md §6.1). */
public class AdminStatsFragment extends Fragment {

    public AdminStatsFragment() {
        super(R.layout.m4_fragment_admin_stats);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Same source as the Dashboard, so both screens always agree
        CampusStats stats = CampusStats.fromBreakdown(
                M4FakeData.createBreakdown(), M4FakeData.LITRES_SAVED);
        List<DepartmentStats> departments = M4FakeData.createDepartments();

        // KPI cards
        TextView lostValue = view.findViewById(R.id.m4_admin_lost_value);
        TextView savedValue = view.findViewById(R.id.m4_admin_saved_value);
        TextView turnaroundValue = view.findViewById(R.id.m4_admin_turnaround_value);
        lostValue.setText(getString(R.string.dashboard_kpi_lost_value, stats.getLitresLostPerDay()));
        savedValue.setText(getString(R.string.dashboard_kpi_saved_value, stats.getLitresSaved()));
        turnaroundValue.setText(getString(R.string.admin_stats_turnaround_value,
                calculateAverageRepairDays(departments)));

        // Department leaderboard: turn each DepartmentStats into a LeaderboardEntry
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

    /**
     * Weighted average: a department that fixed 34 tickets counts more than one that fixed 9.
     * = (sum of tickets × days) ÷ (total tickets)
     */
    private double calculateAverageRepairDays(List<DepartmentStats> departments) {
        int totalTickets = 0;
        double totalDays = 0;
        for (DepartmentStats d : departments) {
            totalTickets += d.getResolvedTickets();
            totalDays += d.getResolvedTickets() * d.getAvgRepairDays();
        }
        return totalTickets == 0 ? 0 : totalDays / totalTickets; // guard: no divide by zero
    }
}