package com.aquatriage.module4_gamification;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.LimitLine;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.ValueFormatter;

import java.text.NumberFormat;
import java.util.ArrayList;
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

        // Trend chart (Lesson 8)
        setUpTrendChart(view, stats.getLitresLostPerDay());

        // Breakdown list
        int maxLoss = breakdown.isEmpty() ? 0 : breakdown.get(0).getLitresLostPerDay(); // sorted, so first = worst
        RecyclerView list = view.findViewById(R.id.m4_dashboard_breakdown);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(new BreakdownAdapter(breakdown, maxLoss));
    }

    private void setUpTrendChart(View view, int currentLoss) {
        LineChart chart = view.findViewById(R.id.m4_dashboard_trend_chart);

        int[] weekly = M4FakeData.createWeeklyLossTrend();
        weekly[weekly.length - 1] = currentLoss; // "Now" always matches the KPI card

        // 1. Turn the numbers into chart points (x = week index, y = litres)
        List<Entry> points = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < weekly.length; i++) {
            points.add(new Entry(i, weekly[i]));
            boolean isLast = i == weekly.length - 1;
            labels.add(isLast ? getString(R.string.dashboard_chart_now)
                    : getString(R.string.dashboard_chart_week, i + 1));
        }

        // Colours from DESIGN.md tokens (never raw hex in Java either)
        int navy = ContextCompat.getColor(requireContext(), R.color.aqua_navy);
        int charcoal = ContextCompat.getColor(requireContext(), R.color.aqua_charcoal);
        int gridGrey = ContextCompat.getColor(requireContext(), R.color.aqua_neutral_tint);
        int amber = ContextCompat.getColor(requireContext(), R.color.aqua_amber);
        int amberInk = ContextCompat.getColor(requireContext(), R.color.aqua_amber_ink);

        // 2. Style the line
        LineDataSet line = new LineDataSet(points, getString(R.string.dashboard_chart_series));
        line.setColor(navy);
        line.setLineWidth(2.5f);
        line.setCircleColor(navy);
        line.setCircleRadius(4f);
        line.setDrawCircleHole(false);
        line.setValueTextColor(navy);   // direct data labels on each point
        line.setValueTextSize(10f);
        // ValueFormatter is an abstract CLASS, not an interface, so it can't be a lambda.
        // We use an "anonymous class" instead: a one-off subclass written inline.
        line.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                return NumberFormat.getIntegerInstance().format((int) value); // 4860 -> "4,860"
            }
        });
        chart.setData(new LineData(line));

        // 3. X axis: week labels along the bottom
        XAxis xAxis = chart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setGranularity(1f); // one label per week, no in-between labels
        xAxis.setTextColor(charcoal);
        xAxis.setValueFormatter(new IndexAxisValueFormatter(labels));

        // 4. Y axis: litres, starting at 0, with the dashed amber target line
        YAxis yAxis = chart.getAxisLeft();
        yAxis.setAxisMinimum(0f);
        yAxis.setTextColor(charcoal);
        yAxis.setGridColor(gridGrey);
        LimitLine target = new LimitLine(M4FakeData.LOSS_TARGET_PER_DAY,
                getString(R.string.dashboard_chart_target, M4FakeData.LOSS_TARGET_PER_DAY));
        target.setLineColor(amber);
        target.setLineWidth(2f);
        target.enableDashedLine(12f, 8f, 0f);
        target.setTextColor(amberInk);
        target.setTextSize(10f);
        yAxis.addLimitLine(target);
        chart.getAxisRight().setEnabled(false); // only one Y axis

        // 5. General look
        chart.getDescription().setEnabled(false);
        chart.getLegend().setEnabled(false);   // the card title already says what the line is
        chart.setTouchEnabled(false);          // static chart; avoids fighting the page scroll
        chart.setExtraOffsets(8f, 16f, 8f, 8f);

        // 6. Accessibility: a screen reader can't "see" a chart, so describe it in words
        chart.setContentDescription(getString(R.string.dashboard_chart_description,
                currentLoss, M4FakeData.LOSS_TARGET_PER_DAY));

        chart.invalidate(); // draw it
    }
}