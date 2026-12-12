package com.aquatriage.module4_gamification;

import android.annotation.SuppressLint;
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
    private int balance; // used to grey out rewards the user can't afford

    public RewardAdapter(List<Reward> rewards, int balance, OnRedeemClickListener listener) {
        this.rewards = rewards;
        this.balance = balance;
        this.listener = listener;
    }

    /** Call this after the balance changes so every row redraws its button. */
    @SuppressLint("NotifyDataSetChanged")
    public void setBalance(int newBalance) {
        balance = newBalance;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public RewardViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View row = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.m4_item_reward, parent, false);
        return new RewardViewHolder(row);
    }

    @Override
    public void onBindViewHolder(@NonNull RewardViewHolder holder, int position) {
        Reward reward = rewards.get(position);
        holder.title.setText(reward.getTitleRes());
        holder.cost.setText(holder.itemView.getContext()
                .getString(R.string.rewards_points_value, reward.getCost()));

        boolean canAfford = reward.getCost() <= balance;
        holder.redeemButton.setEnabled(canAfford); // disabled state uses the grey colour selector
        holder.redeemButton.setOnClickListener(v -> listener.onRedeemClick(reward));
    }

    @Override
    public int getItemCount() {
        return rewards.size();
    }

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