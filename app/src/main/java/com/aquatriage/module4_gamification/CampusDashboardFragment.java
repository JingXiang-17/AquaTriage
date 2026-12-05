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

import java.util.List;

public class CampusDashboardFragment extends Fragment {

    public CampusDashboardFragment() {
        super(R.layout.m4_fragment_dashboard);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        List<FacultyBreakdown> breakdown = M4FakeData.createBreakdown();
        // Worst first (same comparator idea as the leaderboard)
        breakdown.sort((a, b) -> Integer.compare(b.getLitresLostPerDay(), a.getLitresLostPerDay()));

        // KPI cards: totals calculated from the breakdown (one source of truth)
        CampusStats stats = CampusStats.fromBreakdown(breakdown, M4FakeData.LITRES_SAVED);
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
}