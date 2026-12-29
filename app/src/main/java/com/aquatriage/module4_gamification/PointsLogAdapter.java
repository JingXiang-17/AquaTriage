package com.aquatriage.module4_gamification;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;

import java.util.List;

public class PointsLogAdapter extends RecyclerView.Adapter<PointsLogAdapter.LogViewHolder> {

    private final List<PointsTransaction> transactions;

    public PointsLogAdapter(List<PointsTransaction> transactions) {
        this.transactions = transactions;
    }

    @NonNull
    @Override
    public LogViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View row = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.m4_item_points_log, parent, false);
        return new LogViewHolder(row);
    }

    @Override
    public void onBindViewHolder(@NonNull LogViewHolder holder, int position) {
        PointsTransaction t = transactions.get(position);
        Context context = holder.itemView.getContext();

        holder.description.setText(t.getDescription());
        // Relative time, e.g. "Just now" or "2 hours ago"
        long age = System.currentTimeMillis() - t.getTimestampMillis();
        if (age < DateUtils.MINUTE_IN_MILLIS) {
            holder.time.setText(R.string.rewards_log_just_now);
        } else {
            holder.time.setText(DateUtils.getRelativeTimeSpanString(t.getTimestampMillis()));
        }

        // Earned amounts in green, spent amounts in navy
        if (t.getStatus() == PointsTransaction.Status.REJECTED) {
            holder.amount.setText(R.string.rewards_log_amount_rejected);
            holder.amount.setTextColor(ContextCompat.getColor(context, R.color.aqua_charcoal));
        } else if (t.getAmount() >= 0) {
            holder.amount.setText(context.getString(R.string.rewards_log_amount_earned, t.getAmount()));
            holder.amount.setTextColor(ContextCompat.getColor(context, R.color.aqua_success));
        } else {
            holder.amount.setText(context.getString(R.string.rewards_log_amount_spent, -t.getAmount()));
            holder.amount.setTextColor(ContextCompat.getColor(context, R.color.aqua_navy));
        }

        // Status chip colours from DESIGN.md §14.10
        boolean isPending = t.getStatus() == PointsTransaction.Status.PENDING;
        boolean isRejected = t.getStatus() == PointsTransaction.Status.REJECTED;
        holder.status.setText(isPending
                ? R.string.rewards_log_status_pending
                : isRejected
                ? R.string.rewards_log_status_rejected
                : R.string.rewards_log_status_credited);
        int fillColor = isPending ? R.color.aqua_amber_tint
                : isRejected ? R.color.aqua_neutral_tint : R.color.aqua_success_tint;
        int textColor = isPending ? R.color.aqua_amber_ink
                : isRejected ? R.color.aqua_charcoal : R.color.aqua_navy;
        holder.status.setBackgroundTintList(
                ColorStateList.valueOf(ContextCompat.getColor(context, fillColor)));
        holder.status.setTextColor(ContextCompat.getColor(context, textColor));
    }

    @Override
    public int getItemCount() {
        return transactions.size();
    }

    static class LogViewHolder extends RecyclerView.ViewHolder {
        final TextView description;
        final TextView time;
        final TextView amount;
        final TextView status;

        LogViewHolder(@NonNull View itemView) {
            super(itemView);
            description = itemView.findViewById(R.id.m4_log_description);
            time = itemView.findViewById(R.id.m4_log_time);
            amount = itemView.findViewById(R.id.m4_log_amount);
            status = itemView.findViewById(R.id.m4_log_status);
        }
    }
}