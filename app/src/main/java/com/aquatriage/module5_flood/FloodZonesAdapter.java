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
import java.util.Map;

/** Zone-card binder shared by the RecyclerView list and the dashboard's static list
 * (risk badge + Open Zone Detail). */
final class FloodZonesAdapter extends RecyclerView.Adapter<FloodZonesAdapter.Holder> {

    interface Listener {
        void onZoneTapped(FloodZone zone);
    }

    private final List<FloodZone> zones = new ArrayList<>();
    private List<FloodObservation> observations = new ArrayList<>();
    private Map<String, FloodForecast> forecasts = new java.util.HashMap<>();
    private final Listener listener;

    FloodZonesAdapter(Listener listener) {
        this.listener = listener;
    }

    void submit(List<FloodZone> newZones, List<FloodObservation> newObservations,
                Map<String, FloodForecast> newForecasts) {
        zones.clear();
        zones.addAll(newZones);
        observations = newObservations;
        forecasts = newForecasts;
        notifyDataSetChanged();
    }

    /**
     * Binds one zone card into any inflated {@code m5_item_flood_zone} view. Used by
     * both {@link #onBindViewHolder} and static (non-recycler) containers.
     */
    void bindZone(View view, FloodZone zone) {
        android.content.Context context = view.getContext();

        FloodForecast forecast = forecasts.get(zone.id);
        double rainfall = forecast == null ? 0.0 : forecast.worstRainfallMmPerHour();
        int nearbyTags = FloodRiskCalculator.countNearbyObservations(zone, observations);
        FloodRiskCalculator.RiskLevel level = FloodRiskCalculator.zoneRiskLevel(
                zone, forecast, observations);

        view.<TextView>findViewById(R.id.m5_zone_name).setText(zone.name);
        view.<TextView>findViewById(R.id.m5_zone_details).setText(
                context.getString(R.string.m5_zone_card_details,
                        zone.radiusMeters, nearbyTags, rainfall));
        view.<TextView>findViewById(R.id.m5_zone_advice).setText(zone.notes);

        // §15 risk badge: icon + label + colour, never colour alone
        TextView badge = view.findViewById(R.id.m5_zone_risk_badge);
        int fill;
        int textColor;
        String label;
        switch (level) {
            case CRITICAL:
                fill = R.color.aqua_error;
                textColor = R.color.white;
                label = context.getString(R.string.m5_risk_critical);
                break;
            case ELEVATED:
                fill = R.color.aqua_amber_tint;
                textColor = R.color.aqua_amber_ink;
                label = context.getString(R.string.m5_risk_elevated);
                break;
            default:
                fill = R.color.aqua_blue_tint;
                textColor = R.color.aqua_navy;
                label = context.getString(R.string.m5_risk_low);
                break;
        }
        badge.setText(label);
        badge.setBackgroundResource(R.drawable.m5_bg_risk_badge);
        badge.getBackground().setTint(ContextCompat.getColor(context, fill));
        badge.setTextColor(ContextCompat.getColor(context, textColor));

        View.OnClickListener openDetail = v -> {
            if (listener != null) {
                listener.onZoneTapped(zone);
            }
        };
        view.setOnClickListener(openDetail);
        // The button sits on a clickable card; without its own listener it eats
        // the tap and nothing happens.
        View detailButton = view.findViewById(R.id.m5_zone_open_detail);
        if (detailButton != null) {
            detailButton.setOnClickListener(openDetail);
        }
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.m5_item_flood_zone, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        bindZone(holder.itemView, zones.get(position));
    }

    @Override
    public int getItemCount() {
        return zones.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        Holder(@NonNull View itemView) {
            super(itemView);
        }
    }
}
