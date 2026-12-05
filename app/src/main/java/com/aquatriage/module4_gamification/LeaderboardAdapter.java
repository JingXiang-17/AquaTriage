package com.aquatriage.module4_gamification;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

public class LeaderboardAdapter extends RecyclerView.Adapter<LeaderboardAdapter.EntryViewHolder> {

    private final List<LeaderboardEntry> entries = new ArrayList<>();
    @StringRes
    private final int scoreFormatRes; // e.g. "%1$d pts" or "%1$d resolved"

    public LeaderboardAdapter(@StringRes int scoreFormatRes) {
        this.scoreFormatRes = scoreFormatRes;
    }

    /** Swap in a new (already sorted) list, e.g. when the toggle changes. */
    @SuppressLint("NotifyDataSetChanged")
    public void setEntries(List<LeaderboardEntry> newEntries) {
        entries.clear();
        entries.addAll(newEntries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public EntryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View row = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.m4_item_leaderboard, parent, false);
        return new EntryViewHolder(row);
    }

    @Override
    public void onBindViewHolder(@NonNull EntryViewHolder holder, int position) {
        LeaderboardEntry entry = entries.get(position);
        Context context = holder.itemView.getContext();
        int rank = position + 1; // list is sorted, so position 0 = rank 1

        holder.rank.setText(String.valueOf(rank));
        holder.name.setText(entry.getName());
        holder.subtitle.setText(entry.getSubtitle());
        holder.points.setText(context.getString(scoreFormatRes, entry.getPoints()));

        // Top 3 get an amber badge; everyone else neutral grey (set BOTH every time)
        boolean isTopThree = rank <= 3;
        holder.rank.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(context,
                isTopThree ? R.color.aqua_amber_tint : R.color.aqua_neutral_tint)));
        holder.rank.setTextColor(ContextCompat.getColor(context,
                isTopThree ? R.color.aqua_amber_ink : R.color.aqua_charcoal));

        // Highlight the current user's row
        holder.card.setCardBackgroundColor(ContextCompat.getColor(context,
                entry.isCurrentUser() ? R.color.aqua_blue_tint : R.color.aqua_surface));
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    static class EntryViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final TextView rank;
        final TextView name;
        final TextView subtitle;
        final TextView points;

        EntryViewHolder(@NonNull View itemView) {
            super(itemView);
            card = (MaterialCardView) itemView; // the row's root view IS the card
            rank = itemView.findViewById(R.id.m4_leaderboard_rank);
            name = itemView.findViewById(R.id.m4_leaderboard_name);
            subtitle = itemView.findViewById(R.id.m4_leaderboard_subtitle);
            points = itemView.findViewById(R.id.m4_leaderboard_points);
        }
    }
}