package com.aquatriage.module5_flood;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;

import com.aquatriage.R;
import java.util.List;

/** RecyclerView adapter for the Recent FCM Push Alerts list (My Tags screen). */
final class FloodAlertsAdapter extends RecyclerView.Adapter<FloodAlertsAdapter.Holder> {

    private final List<FloodStore.FloodAlert> alerts = new ArrayList<>();
    private final Listener listener;

    interface Listener {
        void onAlertTapped(FloodStore.FloodAlert alert);
    }

    FloodAlertsAdapter(Listener listener) {
        this.listener = listener;
    }

    void submit(List<FloodStore.FloodAlert> newAlerts) {
        alerts.clear();
        alerts.addAll(newAlerts);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.m5_item_alert, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        FloodStore.FloodAlert alert = alerts.get(position);
        View view = holder.itemView;
        view.<TextView>findViewById(R.id.m5_alert_title).setText(
                view.getContext().getString(
                        R.string.m5_alert_list_title,
                        levelLabel(view, alert.level), alert.zoneName));
        view.<TextView>findViewById(R.id.m5_alert_details).setText(
                view.getContext().getString(
                        R.string.m5_alert_list_details,
                        alert.latencyMillis / 1000.0));
        view.setOnClickListener(v -> {
            if (listener != null) {
                listener.onAlertTapped(alert);
            }
        });
    }

    private String levelLabel(View view, FloodRiskCalculator.RiskLevel level) {
        switch (level) {
            case CRITICAL:
                return view.getContext().getString(R.string.m5_risk_critical);
            case ELEVATED:
                return view.getContext().getString(R.string.m5_risk_elevated);
            default:
                return view.getContext().getString(R.string.m5_risk_low);
        }
    }

    @Override
    public int getItemCount() {
        return alerts.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        Holder(@NonNull View itemView) {
            super(itemView);
        }
    }
}
