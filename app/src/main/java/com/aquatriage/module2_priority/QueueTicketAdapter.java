package com.aquatriage.module2_priority;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;
import com.aquatriage.module3_tracking.model.DefectReport;
import com.aquatriage.module3_tracking.model.TicketStatus;
import com.aquatriage.module3_tracking.ui.common.StatusChipHelper;
import com.google.android.material.chip.Chip;

import java.text.NumberFormat;
import java.util.Locale;

/** Rows in the live, department-scoped admin report queue. */
final class QueueTicketAdapter extends ListAdapter<DefectReport, QueueTicketAdapter.ViewHolder> {
    interface OnTicketClickListener {
        void onTicketClick(@NonNull DefectReport report);
    }

    interface OnTicketActionListener {
        void onApprove(@NonNull DefectReport report);

        void onReject(@NonNull DefectReport report);

        void onStatusChange(@NonNull DefectReport report);

        void onClearRejected(@NonNull DefectReport report);
    }

    private static final DiffUtil.ItemCallback<DefectReport> DIFF =
            new DiffUtil.ItemCallback<DefectReport>() {
                @Override public boolean areItemsTheSame(@NonNull DefectReport oldItem,
                                                         @NonNull DefectReport newItem) {
                    return oldItem.getReportId() != null
                            && oldItem.getReportId().equals(newItem.getReportId());
                }

                @Override public boolean areContentsTheSame(@NonNull DefectReport oldItem,
                                                            @NonNull DefectReport newItem) {
                    return oldItem.getStatus().equals(newItem.getStatus())
                            && oldItem.getEstimatedLitresPerDay() == newItem.getEstimatedLitresPerDay()
                            && oldItem.getMeTooCount() == newItem.getMeTooCount()
                            && oldItem.getUpdatedAt() == newItem.getUpdatedAt();
                }
            };

    private final OnTicketClickListener listener;
    @Nullable
    private final OnTicketActionListener actionListener;

    QueueTicketAdapter(@NonNull OnTicketClickListener listener) {
        this(listener, null);
    }

    QueueTicketAdapter(@NonNull OnTicketClickListener listener,
                       @Nullable OnTicketActionListener actionListener) {
        super(DIFF);
        this.listener = listener;
        this.actionListener = actionListener;
    }

    @NonNull
    @Override public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.m2_item_queue_ticket, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DefectReport report = getItem(position);
        Context context = holder.itemView.getContext();
        String faculty = safe(report.getFaculty(), context.getString(R.string.admin_value_not_set));
        String building = safe(report.getBuilding(), context.getString(R.string.admin_value_not_set));
        String room = safe(report.getRoom(), context.getString(R.string.admin_value_not_set));
        holder.location.setText(report.getDisplayLocation());
        holder.locationDetails.setText(context.getString(
                R.string.admin_report_location_details, faculty, building, room));
        String category = safe(report.getFaultCategory(), context.getString(R.string.admin_value_not_set));
        String department = safe(report.getReceivingDepartment(), context.getString(R.string.admin_value_not_set));
        holder.category.setText(context.getString(R.string.priority_category_department, category, department));

        double litres = Math.max(0d, report.getEstimatedLitresPerDay());
        holder.litres.setText(litres <= 0d ? context.getString(R.string.priority_no_water_loss)
                : context.getString(R.string.priority_litres_per_day, format(litres)));
        int meToo = Math.max(0, report.getMeTooCount());
        holder.meToo.setText(context.getResources().getQuantityString(
                R.plurals.priority_me_too_count, meToo, meToo));
        holder.level.setText(context.getString(R.string.admin_priority_score,
                format(litres + meToo)));
        holder.sample.setVisibility(report.isDemo() ? View.VISIBLE : View.GONE);
        holder.score.setVisibility(View.GONE);
        StatusChipHelper.bind(holder.status, report.getTicketStatus());
        holder.itemView.setOnClickListener(view -> listener.onTicketClick(report));

        // Quick actions: decide on Pending; clear on Rejected (admin-side only)
        boolean pendingDecision = actionListener != null && !report.isDemo()
                && report.getTicketStatus() == TicketStatus.PENDING;
        boolean rejectedClear = actionListener != null && !report.isDemo()
                && report.getTicketStatus() == TicketStatus.REJECTED;
        holder.approve.setVisibility(pendingDecision ? View.VISIBLE : View.GONE);
        holder.reject.setVisibility(pendingDecision ? View.VISIBLE : View.GONE);
        holder.setStatus.setVisibility(pendingDecision ? View.VISIBLE : View.GONE);
        holder.clearRejected.setVisibility(rejectedClear ? View.VISIBLE : View.GONE);
        if (pendingDecision) {
            holder.approve.setOnClickListener(v -> actionListener.onApprove(report));
            holder.reject.setOnClickListener(v -> actionListener.onReject(report));
            holder.setStatus.setOnClickListener(v -> actionListener.onStatusChange(report));
        }
        if (rejectedClear) {
            holder.clearRejected.setOnClickListener(v -> actionListener.onClearRejected(report));
        }
    }

    private static String safe(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    private static String format(double value) {
        NumberFormat number = NumberFormat.getNumberInstance(Locale.getDefault());
        number.setMaximumFractionDigits(1);
        return number.format(value);
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final TextView location;
        final TextView locationDetails;
        final Chip status;
        final TextView category;
        final TextView litres;
        final TextView meToo;
        final TextView level;
        final TextView score;
        final Chip sample;
        final View approve;
        final View reject;
        final View setStatus;
        final View clearRejected;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            location = itemView.findViewById(R.id.priority_row_location);
            locationDetails = itemView.findViewById(R.id.priority_row_location_details);
            status = itemView.findViewById(R.id.priority_row_status);
            category = itemView.findViewById(R.id.priority_row_category);
            litres = itemView.findViewById(R.id.priority_row_litres);
            meToo = itemView.findViewById(R.id.priority_row_me_too);
            level = itemView.findViewById(R.id.priority_row_level);
            score = itemView.findViewById(R.id.priority_row_score);
            sample = itemView.findViewById(R.id.priority_row_sample);
            approve = itemView.findViewById(R.id.priority_row_approve);
            reject = itemView.findViewById(R.id.priority_row_reject);
            setStatus = itemView.findViewById(R.id.priority_row_set_status);
            clearRejected = itemView.findViewById(R.id.priority_row_clear_rejected);
        }
    }
}
