package com.aquatriage.General_Module.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;
import com.aquatriage.General_Module.model.User;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

/** Shows the list of users on the admin screen. */
public class UserAdapter extends RecyclerView.Adapter<UserAdapter.Holder> {
    public interface Listener {
        void onToggleRole(User user);
    }

    private final List<User> users = new ArrayList<>();
    private final String currentUserId;
    private final Listener listener;

    public UserAdapter(String currentUserId, Listener listener) {
        this.currentUserId = currentUserId;
        this.listener = listener;
    }

    public void setUsers(List<User> newUsers) {
        users.clear();
        users.addAll(newUsers);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.gm_item_user, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        User u = users.get(position);
        android.content.Context context = holder.itemView.getContext();
        holder.name.setText(u.getFullName());
        holder.details.setText(u.getUsername() + " \u2022 " + u.getEmail());
        holder.role.setText(u.getRole().getLabel());
        // Role badge: navy pill for admins, blue tint for students (colour + label)
        holder.role.setBackgroundResource(R.drawable.m5_bg_risk_badge);
        if (u.isAdmin()) {
            holder.role.getBackground().mutate().setTint(context.getColor(R.color.aqua_navy));
            holder.role.setTextColor(context.getColor(R.color.white));
        } else {
            holder.role.getBackground().mutate().setTint(context.getColor(R.color.aqua_blue_tint));
            holder.role.setTextColor(context.getColor(R.color.aqua_navy));
        }

        boolean isSelf = u.getId().equals(currentUserId);
        holder.action.setVisibility(isSelf ? View.INVISIBLE : View.VISIBLE);
        holder.action.setText(u.isAdmin() ? R.string.gm_make_student : R.string.gm_make_admin);
        holder.action.setOnClickListener(v -> listener.onToggleRole(u));
    }

    @Override
    public int getItemCount() {
        return users.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView details;
        final TextView role;
        final MaterialButton action;

        Holder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.tv_name);
            details = itemView.findViewById(R.id.tv_details);
            role = itemView.findViewById(R.id.tv_role);
            action = itemView.findViewById(R.id.btn_action);
        }
    }
}
