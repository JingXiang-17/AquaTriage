package com.aquatriage.module5_flood;

import android.content.Context;

import androidx.core.content.ContextCompat;

import com.aquatriage.R;
import androidx.core.graphics.ColorUtils;

import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.CopyrightOverlay;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polygon;
import org.osmdroid.views.overlay.infowindow.InfoWindow;

import java.io.File;
import java.util.List;
import java.util.Map;

/**
 * Shared osmdroid campus map setup for Module 5, following the same pattern as
 * the Module 4 dashboard map (MAPNIK tiles, §15 risk-coloured zone circles,
 * InfoWindow taps, OSM attribution).
 */
final class FloodCampusMap {

    /** Campus centre, matches the Module 4 dashboard map. */
    static final double CAMPUS_LAT = 3.1220;
    static final double CAMPUS_LNG = 101.6546;

    private FloodCampusMap() {
    }

    /** osmdroid must be configured before the MapView in a layout is inflated. */
    static void configureOsmdroid(Context context) {
        Context appContext = context.getApplicationContext();
        IConfigurationProvider config = Configuration.getInstance();
        config.setUserAgentValue(appContext.getPackageName()); // OSM tile usage policy
        File cacheDir = new File(appContext.getCacheDir(), "osmdroid");
        config.setOsmdroidBasePath(cacheDir); // private cache, no storage permission
        config.setOsmdroidTileCache(new File(cacheDir, "tiles"));
    }

    /** A zone circle was tapped; open its detail screen. */
    interface ZoneTapListener {
        void onZoneTapped(FloodZone zone);
    }

    static void setUp(MapView mapView, List<FloodZone> zones,
                      List<FloodObservation> observations,
                      Map<String, FloodForecast> forecasts, ZoneTapListener listener) {
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(15.5);
        mapView.getController().setCenter(new GeoPoint(CAMPUS_LAT, CAMPUS_LNG));

        // Let the map handle drags instead of the scrolling page
        mapView.setOnTouchListener((v, event) -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            return false;
        });

        Context context = mapView.getContext();
        for (FloodZone zone : zones) {
            FloodForecast forecast = forecasts.get(zone.id);
            FloodRiskCalculator.RiskLevel level = FloodRiskCalculator.zoneRiskLevel(
                    zone, forecast, observations);
            addZoneCircle(mapView, context, zone, level, listener);
        }

        for (FloodObservation observation : observations) {
            addTagMarker(mapView, context, observation);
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
        mapView.getOverlays().add(0, tapOverlay); // bottom layer, zones get taps first
        mapView.getOverlays().add(new CopyrightOverlay(context)); // required OSM attribution
        mapView.setContentDescription(context.getString(
                R.string.m5_map_description, zones.size(), observations.size()));
        mapView.invalidate();
    }

    /** Centres the map on one zone at a closer zoom (zone detail screen). */
    static void setUpSingleZone(MapView mapView, FloodZone zone,
                                List<FloodObservation> observations,
                                Map<String, FloodForecast> forecasts) {
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(16.5);
        mapView.getController().setCenter(new GeoPoint(zone.latitude, zone.longitude));

        mapView.setOnTouchListener((v, event) -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            return false;
        });

        Context context = mapView.getContext();
        FloodForecast forecast = forecasts.get(zone.id);
        FloodRiskCalculator.RiskLevel level = FloodRiskCalculator.zoneRiskLevel(
                zone, forecast, observations);
        addZoneCircle(mapView, context, zone, level, null);
        for (FloodObservation observation : observations) {
            addTagMarker(mapView, context, observation);
        }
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
        mapView.getOverlays().add(0, tapOverlay);
        mapView.getOverlays().add(new CopyrightOverlay(context));
        mapView.setContentDescription(context.getString(
                R.string.m5_map_description, 1, observations.size()));
        mapView.invalidate();
    }

    static void onResume(MapView mapView) {
        if (mapView != null) {
            mapView.onResume();
        }
    }

    static void onPause(MapView mapView) {
        if (mapView != null) {
            mapView.onPause();
        }
    }

    static void onDestroy(MapView mapView) {
        if (mapView != null) {
            mapView.onDetach();
        }
    }

    // ---------- Overlays ----------

    private static void addZoneCircle(MapView mapView, Context context, FloodZone zone,
                                      FloodRiskCalculator.RiskLevel level,
                                      ZoneTapListener listener) {
        Polygon circle = new Polygon(mapView);
        circle.setPoints(Polygon.pointsAsCircle(
                new GeoPoint(zone.latitude, zone.longitude), zone.radiusMeters));

        // Risk colours from DESIGN.md §15
        int fillRes;
        int outlineRes;
        int labelRes;
        switch (level) {
            case CRITICAL:
                fillRes = R.color.aqua_error;
                outlineRes = R.color.aqua_error;
                labelRes = R.string.m5_risk_critical;
                break;
            case ELEVATED:
                fillRes = R.color.aqua_amber_tint;
                outlineRes = R.color.aqua_amber_mid;
                labelRes = R.string.m5_risk_elevated;
                break;
            default:
                fillRes = R.color.aqua_blue_tint;
                outlineRes = R.color.aqua_blue_strong;
                labelRes = R.string.m5_risk_low;
                break;
        }
        circle.getFillPaint().setColor(ColorUtils.setAlphaComponent(
                ContextCompat.getColor(context, fillRes), 110)); // semi-transparent
        circle.getOutlinePaint().setColor(ContextCompat.getColor(context, outlineRes));
        circle.getOutlinePaint().setStrokeWidth(4f);
        circle.getOutlinePaint().setPathEffect(
                new android.graphics.DashPathEffect(new float[]{20f, 12f}, 0f));
        circle.setTitle(context.getString(R.string.m5_map_zone_title,
                zone.name, context.getString(labelRes))); // text label, not colour alone (§14.9)
        circle.setOnClickListener((polygon, map, tapPoint) -> {
            if (listener != null) {
                listener.onZoneTapped(zone);
            }
            InfoWindow.closeAllInfoWindowsOn(map); // one bubble at a time
            polygon.setInfoWindowLocation(tapPoint);
            polygon.showInfoWindow();
            return true;
        });
        mapView.getOverlays().add(circle);
    }

    private static void addTagMarker(MapView mapView, Context context,
                                     FloodObservation observation) {
        Marker pin = new Marker(mapView);
        pin.setPosition(new GeoPoint(observation.latitude, observation.longitude));
        pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        String tagLabel = FloodObservation.TAG_DRAIN_OVERFLOW.equals(observation.tag)
                ? context.getString(R.string.m5_tag_drain_overflow)
                : context.getString(R.string.m5_tag_water_pooling);
        pin.setTitle(tagLabel);
        pin.setSnippet(context.getString(
                observation.isConfirmed()
                        ? R.string.m5_map_marker_confirmed
                        : R.string.m5_map_marker_pending,
                Math.round(observation.reporterDistanceMeters)));
        pin.setOnMarkerClickListener((marker, map) -> {
            InfoWindow.closeAllInfoWindowsOn(map);
            marker.showInfoWindow();
            return true;
        });
        mapView.getOverlays().add(pin);
    }
}
