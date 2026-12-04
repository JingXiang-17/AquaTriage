package com.aquatriage.module4_gamification;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;
import com.google.android.material.button.MaterialButton;

import java.util.List;

public class RewardAdapter extends RecyclerView.Adapter<RewardAdapter.RewardViewHolder> {

    /** Lets the Fragment decide what happens when Redeem is tapped. */
    public interface OnRedeemClickListener {
        void onRedeemClick(Reward reward);
    }

    private final List<Reward> rewards;
    private final OnRedeemClickListener listener;

    public RewardAdapter(List<Reward> rewards, OnRedeemClickListener listener) {
        this.rewards = rewards;
        this.listener = listener;
    }

    // 1. Make a new empty row from m4_item_reward.xml
    @NonNull
    @Override
    public RewardViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View row = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.m4_item_reward, parent, false);
        return new RewardViewHolder(row);
    }

    // 2. Fill a row with the reward at this position
    @Override
    public void onBindViewHolder(@NonNull RewardViewHolder holder, int position) {
        Reward reward = rewards.get(position);
        holder.title.setText(reward.getTitleRes());
        holder.cost.setText(holder.itemView.getContext()
                .getString(R.string.rewards_points_value, reward.getCost()));
        holder.redeemButton.setOnClickListener(v -> listener.onRedeemClick(reward));
    }

    // 3. Tell RecyclerView how many rows there are
    @Override
    public int getItemCount() {
        return rewards.size();
    }

    /** Holds the views of one row so we only call findViewById once per row. */
    static class RewardViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView cost;
        final MaterialButton redeemButton;

        RewardViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.m4_reward_title);
            cost = itemView.findViewById(R.id.m4_reward_cost);
            redeemButton = itemView.findViewById(R.id.m4_reward_redeem);
        }
    }
}