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

    /**
     * Lets the Fragment decide what happens when Unlock is tapped.
     */
    public interface OnUnlockClickListener {
        void onUnlockClick(Reward reward);
    }

    private final List<Reward> rewards;
    private final OnUnlockClickListener listener;
    private int balance; // used to grey out titles the user can't afford

    public RewardAdapter(List<Reward> rewards, int balance, OnUnlockClickListener listener) {
        this.rewards = rewards;
        this.balance = balance;
        this.listener = listener;
    }

    /**
     * Call this after the balance or an unlock changes so every row redraws its button.
     */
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

        // Set both branches every time, because rows are recycled.
        if (reward.isUnlocked()) {
            holder.unlockButton.setText(R.string.rewards_unlocked);
            holder.unlockButton.setEnabled(false);
        } else {
            holder.unlockButton.setText(R.string.rewards_unlock);
            holder.unlockButton.setEnabled(reward.getCost() <= balance); // grey when unaffordable
        }
        holder.unlockButton.setOnClickListener(v -> listener.onUnlockClick(reward));
    }

    @Override
    public int getItemCount() {
        return rewards.size();
    }

    static class RewardViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView cost;
        final MaterialButton unlockButton;

        RewardViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.m4_reward_title);
            cost = itemView.findViewById(R.id.m4_reward_cost);
            unlockButton = itemView.findViewById(R.id.m4_reward_unlock);
        }
    }
}