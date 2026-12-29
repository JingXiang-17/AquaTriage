package com.aquatriage.module5_flood;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;
import org.osmdroid.views.MapView;

/** Admin map tab with the shared flood map and zone list. */
public class FloodZonesOverviewFragment extends Fragment {
    private MapView mapView;
    private FloodStore store;
    private FloodZonesAdapter adapter;

    public FloodZonesOverviewFragment() { super(R.layout.m5_fragment_zone_overview); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        RecyclerView list = view.findViewById(R.id.m5_zone_overview_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new FloodZonesAdapter(zone -> {
            if (!isAdded() || getContext() == null) return;
            Intent intent = new Intent(requireContext(), FloodZoneDetailActivity.class);
            intent.putExtra(FloodZoneDetailActivity.EXTRA_ZONE_ID, zone.id);
            startActivity(intent);
        });
        list.setAdapter(adapter);
        store = new FloodStore(requireContext());
        renderObservations();
        attachMap(view, store);
        store.startObservationSync(this::renderObservations, error -> {
            if (isAdded() && getView() != null) {
                android.util.Log.e("FloodZonesOverview",
                        "Flood observations could not sync.", error);
                com.google.android.material.snackbar.Snackbar.make(
                        requireView(), R.string.m5_observation_sync_failed,
                        com.google.android.material.snackbar.Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void renderObservations() {
        if (!isAdded() || getView() == null || store == null) return;
        adapter.submit(store.getZones(), store.getObservations(), store.getForecasts());
        if (mapView != null) {
            FloodCampusMap.setUp(mapView, store.getZones(), store.getObservations(),
                    store.getForecasts(), zone -> {
                        if (!isAdded() || getContext() == null) return;
                        Intent intent = new Intent(requireContext(),
                                FloodZoneDetailActivity.class);
                        intent.putExtra(FloodZoneDetailActivity.EXTRA_ZONE_ID, zone.id);
                        startActivity(intent);
                    });
        }
    }

    private void attachMap(@NonNull View root, @NonNull FloodStore store) {
        FrameLayout container = root.findViewById(R.id.m5_zone_overview_map_container);
        try {
            FloodCampusMap.configureOsmdroid(requireContext());
            mapView = new MapView(requireContext());
            container.addView(mapView, new FrameLayout.LayoutParams(-1, -1));
            FloodCampusMap.setUp(mapView, store.getZones(), store.getObservations(), store.getForecasts(), zone -> {
                if (!isAdded() || getContext() == null) return;
                Intent intent = new Intent(requireContext(), FloodZoneDetailActivity.class);
                intent.putExtra(FloodZoneDetailActivity.EXTRA_ZONE_ID, zone.id);
                startActivity(intent);
            });
        } catch (Exception error) {
            TextView fallback = new TextView(requireContext());
            fallback.setText(R.string.m5_map_unavailable);
            fallback.setTextColor(requireContext().getColor(R.color.aqua_navy));
            fallback.setGravity(Gravity.CENTER);
            fallback.setPadding(24, 24, 24, 24);
            container.addView(fallback, new FrameLayout.LayoutParams(-1, -1));
        }
    }

    @Override public void onResume() {
        super.onResume();
        if (mapView != null) FloodCampusMap.onResume(mapView);
    }

    @Override public void onPause() {
        if (mapView != null) FloodCampusMap.onPause(mapView);
        super.onPause();
    }

    @Override public void onDestroyView() {
        if (store != null) {
            store.stopObservationSync();
            store = null;
        }
        adapter = null;
        if (mapView != null) {
            FloodCampusMap.onDestroy(mapView);
            mapView = null;
        }
        super.onDestroyView();
    }
}
