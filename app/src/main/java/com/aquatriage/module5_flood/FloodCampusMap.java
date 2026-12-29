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

    /**
     * Recentres the map on the given position (recenter button behaviour).
     * Always resets the zoom to the street level, like Google Maps' recenter.
     */
    static void centerOn(MapView mapView, double latitude, double longitude) {
        mapView.getController().animateTo(
                new GeoPoint(latitude, longitude), 16.5, null);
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

        // Fresh render: drop every overlay from the previous pass so circles and
        // pins never stack up on repeated renders (stacked fills read darker)
        mapView.getOverlays().clear();
        mapView.invalidate();

        Context context = mapView.getContext();
        for (FloodZone zone : zones) {
            FloodForecast forecast = forecasts.get(zone.id);
            FloodRiskCalculator.RiskLevel level = FloodRiskCalculator.zoneRiskLevel(
                    zone, forecast, observations);
            addZoneCircle(mapView, context, zone, level, null); // map taps never navigate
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
        // Insertion order is the layer order: circles -> pins -> (dot added later
        // by showMyLocation, always appended last, on top). No sorting needed.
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

        // Fresh render: drop overlays from the previous pass
        mapView.getOverlays().clear();
        mapView.invalidate();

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

    /**
     * Shows / moves the persistent "my location" dot (Google Maps style: blue dot
     * with white ring + accuracy circle). Call whenever a GPS fix arrives; the
     * marker instance is reused so the dot stays on the map until removed.
     */
    static void showMyLocation(MapView mapView, double latitude, double longitude,
                               float accuracyMeters) {
        Context context = mapView.getContext();
        GeoPoint position = new GeoPoint(latitude, longitude);

        // Reuse the existing dot marker if present
        Marker dot = findMyLocationMarker(mapView);
        if (dot == null) {
            dot = new Marker(mapView);
            dot.setId(MY_LOCATION_MARKER_ID);
            mapView.getOverlays().add(dot);
        }

        int blue = ContextCompat.getColor(context, R.color.m3_aqua_blue_strong);
        int white = ContextCompat.getColor(context, R.color.white);

        // Blue dot with white ring, drawn into a Bitmap so the marker icon has a
        // real intrinsic size (osmdroid cannot draw plain ShapeDrawables).
        int sizePx = (int) (24 * context.getResources().getDisplayMetrics().density);
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(
                sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
        android.graphics.Paint fill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        fill.setColor(blue);
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx * 0.35f, fill);
        android.graphics.Paint ring = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        ring.setColor(white);
        ring.setStyle(android.graphics.Paint.Style.STROKE);
        ring.setStrokeWidth(sizePx * 0.09f);
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx * 0.42f, ring);
        android.graphics.drawable.BitmapDrawable icon =
                new android.graphics.drawable.BitmapDrawable(context.getResources(), bitmap);
        icon.setBounds(0, 0, sizePx, sizePx);
        dot.setIcon(icon);
        dot.setPanToView(false);
        dot.setPosition(position);
        dot.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
        dot.setEnabled(true);
        dot.setDraggable(false);

        // Accuracy circle in translucent blue
        Polygon accuracy = findAccuracyCircle(mapView);
        if (accuracy == null) {
            accuracy = new Polygon(mapView);
            accuracy.setId(MY_LOCATION_ACCURACY_ID);
            accuracy.getFillPaint().setColor(ColorUtils.setAlphaComponent(blue, 60));
            accuracy.getOutlinePaint().setColor(ColorUtils.setAlphaComponent(blue, 160));
            accuracy.getOutlinePaint().setStrokeWidth(2f);
            accuracy.getOutlinePaint().setPathEffect(null); // solid
            mapView.getOverlays().add(accuracy);
        }
        if (accuracyMeters > 0f) {
            accuracy.setPoints(Polygon.pointsAsCircle(position, accuracyMeters));
            accuracy.setVisible(true);
        } else {
            accuracy.setVisible(false);
        }

        // Re-append the dot + accuracy ring last so they always draw on top.
        // osmdroid's overlay list is a CopyOnWriteArrayList whose iterator cannot
        // remove(), so rebuild via removeAll/addAll instead of iterator.remove().
        java.util.List<org.osmdroid.views.overlay.Overlay> overlays = mapView.getOverlays();
        java.util.List<org.osmdroid.views.overlay.Overlay> dots = new java.util.ArrayList<>();
        for (org.osmdroid.views.overlay.Overlay overlay : overlays) {
            if (isMyLocationOverlay(overlay)) {
                dots.add(overlay);
            }
        }
        if (!dots.isEmpty()) {
            overlays.removeAll(dots);
            overlays.addAll(dots);
        }
        mapView.invalidate();
    }

    /** Removes the "my location" dot and its accuracy circle (e.g. on role change). */
    static void clearMyLocation(MapView mapView) {
        mapView.getOverlays().removeIf(overlay ->
                overlay instanceof org.osmdroid.views.overlay.OverlayWithIW
                        && (MY_LOCATION_MARKER_ID.equals(
                                ((org.osmdroid.views.overlay.OverlayWithIW) overlay).getId())
                        || MY_LOCATION_ACCURACY_ID.equals(
                                ((org.osmdroid.views.overlay.OverlayWithIW) overlay).getId())));
        mapView.invalidate();
    }

    private static final String MY_LOCATION_MARKER_ID = "m5_my_location_marker";
    private static final String MY_LOCATION_ACCURACY_ID = "m5_my_location_accuracy";

    private static Marker findMyLocationMarker(MapView mapView) {
        for (org.osmdroid.views.overlay.Overlay overlay : mapView.getOverlays()) {
            if (overlay instanceof Marker && MY_LOCATION_MARKER_ID.equals(
                    ((Marker) overlay).getId())) {
                return (Marker) overlay;
            }
        }
        return null;
    }

    private static Polygon findAccuracyCircle(MapView mapView) {
        for (org.osmdroid.views.overlay.Overlay overlay : mapView.getOverlays()) {
            if (overlay instanceof Polygon && MY_LOCATION_ACCURACY_ID.equals(
                    ((Polygon) overlay).getId())) {
                return (Polygon) overlay;
            }
        }
        return null;
    }

    // ---------- Overlays ----------

    private static boolean isMyLocationOverlay(org.osmdroid.views.overlay.Overlay overlay) {
        return overlay instanceof org.osmdroid.views.overlay.OverlayWithIW
                && (MY_LOCATION_MARKER_ID.equals(
                        ((org.osmdroid.views.overlay.OverlayWithIW) overlay).getId())
                || MY_LOCATION_ACCURACY_ID.equals(
                        ((org.osmdroid.views.overlay.OverlayWithIW) overlay).getId()));
    }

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
                ContextCompat.getColor(context, fillRes), 66)); // light fill so tiles stay visible
        circle.getOutlinePaint().setColor(ContextCompat.getColor(context, outlineRes));
        circle.getOutlinePaint().setStrokeWidth(4f);
        circle.getOutlinePaint().setPathEffect(null); // solid outline, matching Module 4 Campus map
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
