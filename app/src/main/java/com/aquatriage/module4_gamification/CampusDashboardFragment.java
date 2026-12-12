package com.aquatriage.module4_gamification;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.core.graphics.ColorUtils;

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

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.CopyrightOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polygon;

import java.io.File;

public class CampusDashboardFragment extends Fragment {

    private MapView mapView; // kept as a field so the lifecycle methods can reach it

    public CampusDashboardFragment() {
        super(R.layout.m4_fragment_dashboard);
    }

    // onCreate runs BEFORE the layout is inflated. osmdroid must be configured
    // before the MapView in the XML is created, so this can't go in onViewCreated.
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Context appContext = requireContext().getApplicationContext();
        Configuration config = Configuration.getInstance();
        config.setUserAgentValue(appContext.getPackageName()); // required by the OpenStreetMap tile policy
        File cacheDir = new File(appContext.getCacheDir(), "osmdroid");
        config.setOsmdroidBasePath(cacheDir);                  // app's private cache: no storage permission needed
        config.setOsmdroidTileCache(new File(cacheDir, "tiles"));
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

        // Trend chart
        setUpTrendChart(view, stats.getLitresLostPerDay());
        // Campus map
        setUpCampusMap(view);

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

    private void setUpCampusMap(View view) {
        mapView = view.findViewById(R.id.m4_dashboard_map);
        mapView.setTileSource(TileSourceFactory.MAPNIK); // standard OpenStreetMap tiles
        mapView.setMultiTouchControls(true);             // pinch to zoom
        mapView.getController().setZoom(15.5);
        mapView.getController().setCenter(new GeoPoint(M4FakeData.CAMPUS_LAT, M4FakeData.CAMPUS_LNG));

        // The page scrolls vertically; without this, dragging the map would scroll the page instead.
        mapView.setOnTouchListener((v, event) -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            return false; // false = let the map handle the touch as normal
        });

        // 1. Flood zones first, so pins are drawn on top of them
        List<FloodZoneCircle> zones = M4FakeData.createFloodZones();
        for (FloodZoneCircle zone : zones) {
            Polygon circle = new Polygon(mapView);
            circle.setPoints(Polygon.pointsAsCircle(
                    new GeoPoint(zone.getLatitude(), zone.getLongitude()), zone.getRadiusMetres()));

            int fill;
            int outline;
            int riskLabel;
            switch (zone.getRisk()) {            // switch on an enum: one branch per risk level
                case CRITICAL:
                    fill = R.color.aqua_error;
                    outline = R.color.aqua_error;
                    riskLabel = R.string.dashboard_risk_critical;
                    break;
                case ELEVATED:
                    fill = R.color.aqua_amber_tint;
                    outline = R.color.aqua_amber_mid;
                    riskLabel = R.string.dashboard_risk_elevated;
                    break;
                default: // LOW
                    fill = R.color.aqua_blue_tint;
                    outline = R.color.aqua_blue_strong;
                    riskLabel = R.string.dashboard_risk_low;
                    break;
            }
            // Semi-transparent fill (alpha 110 of 255) so the streets underneath stay visible
            circle.getFillPaint().setColor(ColorUtils.setAlphaComponent(
                    ContextCompat.getColor(requireContext(), fill), 110));
            circle.getOutlinePaint().setColor(ContextCompat.getColor(requireContext(), outline));
            circle.getOutlinePaint().setStrokeWidth(4f);
            // Label = text, not just colour (DESIGN.md §14.9: never colour alone)
            circle.setTitle(getString(R.string.dashboard_map_zone_title,
                    zone.getName(), getString(riskLabel)));
            mapView.getOverlays().add(circle);
        }

        // 2. Defect pins: tap one to see its name and estimated loss
        List<MapDefect> defects = M4FakeData.createMapDefects();
        for (MapDefect defect : defects) {
            Marker pin = new Marker(mapView);
            pin.setPosition(new GeoPoint(defect.getLatitude(), defect.getLongitude()));
            pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM); // pin tip sits on the spot
            pin.setTitle(defect.getLabel());
            pin.setSnippet(getString(R.string.dashboard_kpi_lost_value, defect.getLitresPerDay()));
            mapView.getOverlays().add(pin);
        }

        // 3. OpenStreetMap's licence requires showing "© OpenStreetMap contributors"
        mapView.getOverlays().add(new CopyrightOverlay(requireContext()));

        mapView.setContentDescription(getString(R.string.dashboard_map_description,
                defects.size(), zones.size()));
        mapView.invalidate();
    }

    // ---------- Lifecycle: the map must be told when the screen pauses and resumes ----------

    @Override
    public void onResume() {
        super.onResume();
        if (mapView != null) {
            mapView.onResume(); // restart tile loading
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mapView != null) {
            mapView.onPause(); // stop tile loading in the background (saves battery and data)
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (mapView != null) {
            mapView.onDetach(); // release the map's resources
            mapView = null;     // the view is gone, so don't keep a reference to it
        }
    }
}