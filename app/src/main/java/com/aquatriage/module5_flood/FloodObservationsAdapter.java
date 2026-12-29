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

/** RecyclerView adapter for flood observation cards (recent list and My Tags / All Reports). */
final class FloodObservationsAdapter extends RecyclerView.Adapter<FloodObservationsAdapter.Holder> {

    interface Listener {
        void onObservationTapped(FloodObservation observation);
    }

    interface WithdrawListener {
        void onWithdrawRequested(FloodObservation observation);
    }

    interface ConfirmListener {
        void onConfirmRequested(FloodObservation observation);
    }

    /** Admin-only: verify one pending tag from its card (small tick icon). */
    interface VerifyListener {
        void onVerifyRequested(FloodObservation observation);
    }

    private final List<FloodObservation> observations = new ArrayList<>();
    private final List<FloodZone> zones = new ArrayList<>();
    private final Listener listener;
    private final boolean showZoneName;
    private final WithdrawListener withdrawListener;
    private final ConfirmListener confirmListener;
    private final VerifyListener verifyListener;

    FloodObservationsAdapter(boolean showZoneName, Listener listener) {
        this(showZoneName, listener, null, null, null);
    }

    /** Student variant: withdraw button on pending rows (My Tags). */
    FloodObservationsAdapter(boolean showZoneName, Listener listener,
                             WithdrawListener withdrawListener) {
        this(showZoneName, listener, withdrawListener, null, null);
    }

    /** Student variant: withdraw + confirm button. */
    FloodObservationsAdapter(boolean showZoneName, Listener listener,
                             WithdrawListener withdrawListener,
                             ConfirmListener confirmListener) {
        this(showZoneName, listener, withdrawListener, confirmListener, null);
    }

    /** Admin variant: verify tick on pending rows, no withdraw. */
    FloodObservationsAdapter(boolean showZoneName, Listener listener,
                             VerifyListener verifyListener) {
        this(showZoneName, listener, null, null, verifyListener);
    }

    private FloodObservationsAdapter(boolean showZoneName, Listener listener,
                                     WithdrawListener withdrawListener,
                                     ConfirmListener confirmListener,
                                     VerifyListener verifyListener) {
        this.showZoneName = showZoneName;
        this.listener = listener;
        this.withdrawListener = withdrawListener;
        this.confirmListener = confirmListener;
        this.verifyListener = verifyListener;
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
        String reporter = observation.reporterName != null && !observation.reporterName.trim().isEmpty()
                ? observation.reporterName.trim()
                : (observation.reporterId != null && observation.reporterId.startsWith("seed-")
                    ? "Campus Reporter" : "Student");

        StringBuilder details = new StringBuilder();
        details.append("By ").append(reporter);
        if (zoneName != null) {
            details.append(" • ").append(zoneName);
        }
        details.append(" • ").append(relative);
        detailsView.setText(details.toString());

        TextView statusView = holder.itemView.findViewById(R.id.m5_observation_status);
        View withdrawButton = holder.itemView.findViewById(R.id.m5_observation_withdraw);
        View confirmButton = holder.itemView.findViewById(R.id.m5_observation_confirm);
        View verifyButton = holder.itemView.findViewById(R.id.m5_observation_verify);
        boolean adminViewing = verifyListener != null;
        String currentUid = com.aquatriage.General_Module.auth.FirebaseSession.currentUid();
        boolean isOwnReport = currentUid != null && currentUid.equals(observation.reporterId);

        if (observation.isConfirmed()) {
            // +pts is a student-facing reward; admins just see the confirmed state
            if (adminViewing) {
                statusView.setText(context.getString(R.string.m5_status_confirmed));
                statusView.setTextColor(ContextCompat.getColor(context, R.color.aqua_success));
            } else {
                statusView.setText(context.getString(
                        R.string.m5_status_points_credited, observation.pointsCredited));
                statusView.setTextColor(ContextCompat.getColor(context, R.color.aqua_success));
            }
        } else {
            statusView.setText(context.getString(R.string.m5_status_pending));
            statusView.setTextColor(ContextCompat.getColor(context, R.color.aqua_amber_ink));
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onObservationTapped(observation);
            }
        });

        if (withdrawButton != null) {
            // Withdraw is for the student's own pending report
            boolean withdrawable = withdrawListener != null && !observation.isConfirmed() && isOwnReport;
            withdrawButton.setVisibility(withdrawable ? View.VISIBLE : View.GONE);
            withdrawButton.setOnClickListener(v -> {
                if (withdrawListener != null) {
                    withdrawListener.onWithdrawRequested(observation);
                }
            });
        }
        if (confirmButton != null) {
            // Confirm is for other students to confirm a pending report
            boolean confirmable = confirmListener != null && !observation.isConfirmed() && !isOwnReport && !adminViewing;
            confirmButton.setVisibility(confirmable ? View.VISIBLE : View.GONE);
            confirmButton.setOnClickListener(v -> {
                if (confirmListener != null) {
                    confirmListener.onConfirmRequested(observation);
                }
            });
        }
        if (verifyButton != null) {
            boolean verifiable = verifyListener != null && !observation.isConfirmed();
            verifyButton.setVisibility(verifiable ? View.VISIBLE : View.GONE);
            verifyButton.setOnClickListener(v -> {
                if (verifyListener != null) {
                    verifyListener.onVerifyRequested(observation);
                }
            });
        }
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
