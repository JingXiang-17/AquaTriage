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

public class CampusDashboardFragment extends Fragment {

    // Saved water can't be calculated from active tickets, so it stays a fake total for now
    private static final int FAKE_LITRES_SAVED = 128400;

    public CampusDashboardFragment() {
        super(R.layout.m4_fragment_dashboard);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        List<FacultyBreakdown> breakdown = createFakeBreakdown();
        // Worst first (same comparator idea as the leaderboard)
        breakdown.sort((a, b) -> Integer.compare(b.getLitresLostPerDay(), a.getLitresLostPerDay()));

        // KPI cards: totals calculated from the breakdown (one source of truth)
        CampusStats stats = calculateStats(breakdown);
        TextView lostValue = view.findViewById(R.id.m4_dashboard_lost_value);
        TextView savedValue = view.findViewById(R.id.m4_dashboard_saved_value);
        TextView activeValue = view.findViewById(R.id.m4_dashboard_active_value);
        lostValue.setText(getString(R.string.dashboard_kpi_lost_value, stats.getLitresLostPerDay()));
        savedValue.setText(getString(R.string.dashboard_kpi_saved_value, stats.getLitresSaved()));
        activeValue.setText(getString(R.string.dashboard_kpi_active_value, stats.getActiveDefects()));

        // Breakdown list
        int maxLoss = breakdown.isEmpty() ? 0 : breakdown.get(0).getLitresLostPerDay(); // sorted, so first = worst
        RecyclerView list = view.findViewById(R.id.m4_dashboard_breakdown);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(new BreakdownAdapter(breakdown, maxLoss));
    }

    private CampusStats calculateStats(List<FacultyBreakdown> breakdown) {
        int totalLost = 0;
        int totalActive = 0;
        for (FacultyBreakdown row : breakdown) {
            totalLost += row.getLitresLostPerDay();
            totalActive += row.getActiveDefects();
        }
        return new CampusStats(totalLost, FAKE_LITRES_SAVED, totalActive);
    }

    /** Fake data, deliberately unsorted. Losses add up to 4,860 L/day; active defects to 23. */
    private List<FacultyBreakdown> createFakeBreakdown() {
        List<FacultyBreakdown> list = new ArrayList<>();
        list.add(new FacultyBreakdown("KK10", 640, 4, 12));
        list.add(new FacultyBreakdown("FSKTM", 1620, 6, 14));
        list.add(new FacultyBreakdown("Faculty of Science", 260, 3, 6));
        list.add(new FacultyBreakdown("KK12", 1380, 5, 11));
        list.add(new FacultyBreakdown("Faculty of Engineering", 960, 5, 9));
        return list;
    }
}