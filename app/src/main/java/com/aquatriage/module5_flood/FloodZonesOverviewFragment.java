package com.aquatriage.module5_flood;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;

/**
 * Admin "Map" tab (NAVIGATION.md §6): zone list with live risk badges plus
 * an entry point into the full flood dashboard. The dashboard itself stays
 * a full-screen activity (osmdroid lifecycle + location permission flow).
 */
public class FloodZonesOverviewFragment extends Fragment {

    public FloodZonesOverviewFragment() {
        super(R.layout.m5_fragment_zone_overview);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        view.findViewById(R.id.m5_zone_overview_open_map).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), FloodDashboardActivity.class)));

        RecyclerView list = view.findViewById(R.id.m5_zone_overview_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));

        FloodZonesAdapter adapter = new FloodZonesAdapter(zone -> {
            Intent intent = new Intent(requireContext(), FloodZoneDetailActivity.class);
            intent.putExtra(FloodZoneDetailActivity.EXTRA_ZONE_ID, zone.id);
            startActivity(intent);
        });
        list.setAdapter(adapter);

        // Local snapshot read; risk refreshes whenever the tab is re-shown.
        FloodStore store = new FloodStore(requireContext());
        adapter.submit(store.getZones(), store.getObservations(), store.getForecasts());
    }

    @Override
    public void onResume() {
        super.onResume();
        View view = getView();
        if (view == null) {
            return;
        }
        // Re-read so a zone detail / dashboard visit reflects immediately.
        RecyclerView list = view.findViewById(R.id.m5_zone_overview_list);
        FloodZonesAdapter adapter = (FloodZonesAdapter) list.getAdapter();
        if (adapter != null) {
            FloodStore store = new FloodStore(requireContext());
            adapter.submit(store.getZones(), store.getObservations(), store.getForecasts());
        }
    }
}
