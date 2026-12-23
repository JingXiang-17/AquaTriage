package com.aquatriage.module4_gamification;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;
import com.aquatriage.module5_flood.FloodDashboardActivity;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.LimitLine;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.ValueFormatter;

import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.infowindow.InfoWindow;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.CopyrightOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polygon;

import java.io.File;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;

/** Campus Water Dashboard tab (NAVIGATION.md §3.1). */
public class CampusDashboardFragment extends Fragment {

    private MapView mapView;

    public CampusDashboardFragment() {
        super(R.layout.m4_fragment_dashboard);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // osmdroid must be configured before the MapView in the layout is inflated.
        Context appContext = requireContext().getApplicationContext();
        IConfigurationProvider config = Configuration.getInstance();
        config.setUserAgentValue(appContext.getPackageName()); // required by the OSM tile usage policy
        File cacheDir = new File(appContext.getCacheDir(), "osmdroid");
        config.setOsmdroidBasePath(cacheDir);                  // private cache, no storage permission needed
        config.setOsmdroidTileCache(new File(cacheDir, "tiles"));
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        List<FacultyBreakdown> breakdown = M4FakeData.createBreakdown();
        breakdown.sort((a, b) -> Integer.compare(b.getLitresLostPerDay(), a.getLitresLostPerDay())); // highest loss first

        // KPI totals are calculated from the breakdown so the cards and list always match
        CampusStats stats = CampusStats.fromBreakdown(breakdown, M4FakeData.LITRES_SAVED);
        TextView lostValue = view.findViewById(R.id.m4_dashboard_lost_value);
        TextView savedValue = view.findViewById(R.id.m4_dashboard_saved_value);
        TextView activeValue = view.findViewById(R.id.m4_dashboard_active_value);
        lostValue.setText(getString(R.string.dashboard_kpi_lost_value, stats.getLitresLostPerDay()));
        savedValue.setText(getString(R.string.dashboard_kpi_saved_value, stats.getLitresSaved()));
        activeValue.setText(getString(R.string.dashboard_kpi_active_value, stats.getActiveDefects()));

        setUpTrendChart(view, stats.getLitresLostPerDay());
        setUpCampusMap(view);

        // Flood Watch entry (module 5 add-on)
        view.findViewById(R.id.m4_dashboard_flood_watch).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), FloodDashboardActivity.class)));

        // Faculty / college breakdown
        int maxLoss = breakdown.isEmpty() ? 0 : breakdown.get(0).getLitresLostPerDay();
        RecyclerView list = view.findViewById(R.id.m4_dashboard_breakdown);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(new BreakdownAdapter(breakdown, maxLoss));
    }

    // ---------- Trend chart ----------

    private void setUpTrendChart(View view, int currentLoss) {
        LineChart chart = view.findViewById(R.id.m4_dashboard_trend_chart);

        int[] weekly = M4FakeData.createWeeklyLossTrend();
        weekly[weekly.length - 1] = currentLoss; // latest point matches the KPI card

        List<Entry> points = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < weekly.length; i++) {
            points.add(new Entry(i, weekly[i]));
            boolean isLast = i == weekly.length - 1;
            labels.add(isLast ? getString(R.string.dashboard_chart_now)
                              : getString(R.string.dashboard_chart_week, i + 1));
        }

        int navy = ContextCompat.getColor(requireContext(), R.color.aqua_navy);
        int charcoal = ContextCompat.getColor(requireContext(), R.color.aqua_charcoal);
        int gridGrey = ContextCompat.getColor(requireContext(), R.color.aqua_neutral_tint);
        int amber = ContextCompat.getColor(requireContext(), R.color.aqua_amber);
        int amberInk = ContextCompat.getColor(requireContext(), R.color.aqua_amber_ink);

        LineDataSet line = new LineDataSet(points, getString(R.string.dashboard_chart_series));
        line.setColor(navy);
        line.setLineWidth(2.5f);
        line.setCircleColor(navy);
        line.setCircleRadius(4f);
        line.setDrawCircleHole(false);
        line.setValueTextColor(navy); // direct data labels (DESIGN.md §14.10)
        line.setValueTextSize(10f);
        line.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                return NumberFormat.getIntegerInstance().format((int) value); // e.g. 4,860
            }
        });
        chart.setData(new LineData(line));

        XAxis xAxis = chart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setGranularity(1f); // one label per week
        xAxis.setTextColor(charcoal);
        xAxis.setValueFormatter(new IndexAxisValueFormatter(labels));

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
        chart.getAxisRight().setEnabled(false);

        chart.getDescription().setEnabled(false);
        chart.getLegend().setEnabled(false);
        chart.setTouchEnabled(false); // static chart, so it doesn't interfere with page scrolling
        chart.setExtraOffsets(8f, 16f, 8f, 8f);
        chart.setContentDescription(getString(R.string.dashboard_chart_description,
                currentLoss, M4FakeData.LOSS_TARGET_PER_DAY)); // read by screen readers
        chart.invalidate();
    }

    // ---------- Campus map ----------

    private void setUpCampusMap(View view) {
        mapView = view.findViewById(R.id.m4_dashboard_map);
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(15.5);
        mapView.getController().setCenter(new GeoPoint(M4FakeData.CAMPUS_LAT, M4FakeData.CAMPUS_LNG));

        // Let the map handle drags instead of the scrolling page
        mapView.setOnTouchListener((v, event) -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            return false;
        });

        // Flood zones are added first so defect pins are drawn on top
        List<FloodZoneCircle> zones = M4FakeData.createFloodZones();
        for (FloodZoneCircle zone : zones) {
            Polygon circle = new Polygon(mapView);
            circle.setPoints(Polygon.pointsAsCircle(
                    new GeoPoint(zone.getLatitude(), zone.getLongitude()), zone.getRadiusMetres()));

            // Risk colours from DESIGN.md §15
            int fill;
            int outline;
            int riskLabel;
            switch (zone.getRisk()) {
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
                default:
                    fill = R.color.aqua_blue_tint;
                    outline = R.color.aqua_blue_strong;
                    riskLabel = R.string.dashboard_risk_low;
                    break;
            }
            circle.getFillPaint().setColor(ColorUtils.setAlphaComponent(
                    ContextCompat.getColor(requireContext(), fill), 110)); // semi-transparent
            circle.getOutlinePaint().setColor(ContextCompat.getColor(requireContext(), outline));
            circle.getOutlinePaint().setStrokeWidth(4f);
            circle.setTitle(getString(R.string.dashboard_map_zone_title,
                    zone.getName(), getString(riskLabel))); // text label, not colour alone (DESIGN.md §14.9)
            circle.setOnClickListener((polygon, map, tapPoint) -> {
                InfoWindow.closeAllInfoWindowsOn(map); // one bubble at a time
                polygon.setInfoWindowLocation(tapPoint);
                polygon.showInfoWindow();
                return true;
            });
            mapView.getOverlays().add(circle);
        }

        List<MapDefect> defects = M4FakeData.createMapDefects();
        for (MapDefect defect : defects) {
            Marker pin = new Marker(mapView);
            pin.setPosition(new GeoPoint(defect.getLatitude(), defect.getLongitude()));
            pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            pin.setTitle(defect.getLabel());
            pin.setSnippet(getString(R.string.dashboard_kpi_lost_value, defect.getLitresPerDay()));
            pin.setOnMarkerClickListener((marker, map) -> {
                InfoWindow.closeAllInfoWindowsOn(map); // one bubble at a time
                marker.showInfoWindow();
                return true;
            });
            mapView.getOverlays().add(pin);
        }

        // Tapping empty map space closes any open bubble
        MapEventsOverlay tapOverlay = new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                InfoWindow.closeAllInfoWindowsOn(mapView);
                return true;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                return false;
            }
        });
        mapView.getOverlays().add(0, tapOverlay); // bottom layer, so pins and zones get taps first
        mapView.getOverlays().add(new CopyrightOverlay(requireContext())); // required OSM attribution
        mapView.setContentDescription(getString(R.string.dashboard_map_description,
                defects.size(), zones.size()));
        mapView.invalidate();
    }

    // ---------- Map lifecycle ----------

    @Override
    public void onResume() {
        super.onResume();
        if (mapView != null) {
            mapView.onResume();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mapView != null) {
            mapView.onPause();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (mapView != null) {
            mapView.onDetach();
            mapView = null; // avoid holding a reference to a destroyed view
        }
    }
}
