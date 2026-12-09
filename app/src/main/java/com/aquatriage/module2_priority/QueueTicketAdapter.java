package com.aquatriage.module2_priority;

import android.content.Context;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;

/** Rows of the admin queue (DESIGN.md §14.11). */
final class QueueTicketAdapter extends ListAdapter<Ticket, QueueTicketAdapter.ViewHolder> {
    interface OnTicketClickListener {
        void onTicketClick(Ticket ticket);
    }

    private static final DiffUtil.ItemCallback<Ticket> DIFF = new DiffUtil.ItemCallback<Ticket>() {
        @Override
        public boolean areItemsTheSame(@NonNull Ticket oldItem, @NonNull Ticket newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Ticket oldItem, @NonNull Ticket newItem) {
            return oldItem.equals(newItem);
        }
    };

    private final OnTicketClickListener listener;

    QueueTicketAdapter(OnTicketClickListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.m2_item_queue_ticket, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Ticket ticket = getItem(position);
        Context context = holder.itemView.getContext();
        PriorityLevel level = PriorityCalculator.levelFor(ticket);

        holder.location.setText(ticket.getLocationLabel());
        holder.category.setText(TicketDisplay.categoryAndDepartment(context, ticket));
        holder.litres.setText(TicketDisplay.litres(context, ticket.getLitresPerDay()));
        holder.meToo.setText(TicketDisplay.meTooCount(context, ticket.getMeTooCount()));
        holder.level.setText(TicketDisplay.priorityLabel(level));
        holder.level.setTypeface(null, level == PriorityLevel.HIGH ? Typeface.BOLD : Typeface.NORMAL);
        holder.score.setText(TicketDisplay.score(context, ticket));
        TicketDisplay.bindStatusChip(holder.status, ticket.getStatus());
        holder.itemView.setOnClickListener(view -> listener.onTicketClick(ticket));
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final TextView location;
        final TextView status;
        final TextView category;
        final TextView litres;
        final TextView meToo;
        final TextView level;
        final TextView score;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            location = itemView.findViewById(R.id.priority_row_location);
            status = itemView.findViewById(R.id.priority_row_status);
            category = itemView.findViewById(R.id.priority_row_category);
            litres = itemView.findViewById(R.id.priority_row_litres);
            meToo = itemView.findViewById(R.id.priority_row_me_too);
            level = itemView.findViewById(R.id.priority_row_level);
            score = itemView.findViewById(R.id.priority_row_score);
        }
    }
}
