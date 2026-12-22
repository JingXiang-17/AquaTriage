package com.aquatriage.module5_flood;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;

import java.util.ArrayList;
import java.util.List;

/** RecyclerView adapter for flood observation cards (recent list and My Tags). */
final class FloodObservationsAdapter extends RecyclerView.Adapter<FloodObservationsAdapter.Holder> {

    interface Listener {
        void onObservationTapped(FloodObservation observation);
    }

    private final List<FloodObservation> observations = new ArrayList<>();
    private final List<FloodZone> zones = new ArrayList<>();
    private final Listener listener;
    private final boolean showZoneName;

    FloodObservationsAdapter(boolean showZoneName, Listener listener) {
        this.showZoneName = showZoneName;
        this.listener = listener;
    }

    void submit(List<FloodObservation> newObservations, List<FloodZone> newZones) {
        observations.clear();
        observations.addAll(newObservations);
        zones.clear();
        zones.addAll(newZones);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.m5_item_observation, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        FloodObservation observation = observations.get(position);
        android.content.Context context = holder.itemView.getContext();

        TextView tagView = holder.itemView.findViewById(R.id.m5_observation_tag);
        String tagLabel = FloodObservation.TAG_DRAIN_OVERFLOW.equals(observation.tag)
                ? context.getString(R.string.m5_tag_drain_overflow)
                : context.getString(R.string.m5_tag_water_pooling);
        String zoneName = zoneNameFor(observation.zoneId);
        tagView.setText(showZoneName && zoneName != null
                ? context.getString(R.string.m5_observation_title, tagLabel, zoneName)
                : tagLabel);

        TextView detailsView = holder.itemView.findViewById(R.id.m5_observation_details);
        String relative = relativeTime(context, observation.createdAt);
        if (showZoneName || zoneName == null) {
            detailsView.setText(context.getString(
                    R.string.m5_observation_details_gps,
                    Math.round(observation.reporterDistanceMeters),
                    observation.confirmations, relative));
        } else {
            detailsView.setText(context.getString(
                    R.string.m5_observation_details_zone,
                    zoneName, Math.round(observation.reporterDistanceMeters),
                    observation.confirmations, relative));
        }

        TextView statusView = holder.itemView.findViewById(R.id.m5_observation_status);
        if (observation.isConfirmed()) {
            statusView.setText(context.getString(
                    R.string.m5_status_points_credited, observation.pointsCredited));
            statusView.setTextColor(ContextCompat.getColor(context, R.color.aqua_success));
        } else {
            statusView.setText(context.getString(R.string.m5_status_pending));
            statusView.setTextColor(ContextCompat.getColor(context, R.color.aqua_amber_ink));
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onObservationTapped(observation);
            }
        });
    }

    @Override
    public int getItemCount() {
        return observations.size();
    }

    private String zoneNameFor(String zoneId) {
        for (FloodZone zone : zones) {
            if (zone.id.equals(zoneId)) {
                return zone.name;
            }
        }
        return null;
    }

    private String relativeTime(android.content.Context context, long createdAt) {
        long minutes = Math.max(0, (System.currentTimeMillis() - createdAt) / 60_000L);
        if (minutes < 1) {
            return context.getString(R.string.m5_time_just_now);
        }
        return context.getString(R.string.m5_time_minutes_ago, minutes);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        Holder(@NonNull View itemView) {
            super(itemView);
        }
    }
}
