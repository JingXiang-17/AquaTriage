package com.aquatriage.module4_gamification;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.List;

public class BreakdownAdapter extends RecyclerView.Adapter<BreakdownAdapter.BreakdownViewHolder> {

    private final List<FacultyBreakdown> rows;
    private final int maxLoss; // the worst faculty's loss = a full bar

    public BreakdownAdapter(List<FacultyBreakdown> rows, int maxLoss) {
        this.rows = rows;
        this.maxLoss = maxLoss;
    }

    @NonNull
    @Override
    public BreakdownViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View row = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.m4_item_breakdown, parent, false);
        return new BreakdownViewHolder(row);
    }

    @Override
    public void onBindViewHolder(@NonNull BreakdownViewHolder holder, int position) {
        FacultyBreakdown row = rows.get(position);
        Context context = holder.itemView.getContext();

        holder.name.setText(row.getName());
        holder.lost.setText(context.getString(
                R.string.dashboard_kpi_lost_value, row.getLitresLostPerDay()));
        holder.counts.setText(context.getString(
                R.string.dashboard_breakdown_counts, row.getResolvedDefects(), row.getActiveDefects()));

        // Bar length = this faculty's loss compared to the worst faculty
        holder.bar.setMax(Math.max(maxLoss, 1)); // avoid max = 0
        holder.bar.setProgress(row.getLitresLostPerDay());
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class BreakdownViewHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView lost;
        final TextView counts;
        final LinearProgressIndicator bar;

        BreakdownViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.m4_breakdown_name);
            lost = itemView.findViewById(R.id.m4_breakdown_lost);
            counts = itemView.findViewById(R.id.m4_breakdown_counts);
            bar = itemView.findViewById(R.id.m4_breakdown_bar);
        }
    }
}