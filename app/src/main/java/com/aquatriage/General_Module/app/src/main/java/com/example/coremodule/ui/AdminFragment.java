package com.example.coremodule.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.coremodule.CoreApp;
import com.example.coremodule.R;
import com.example.coremodule.model.Role;
import com.example.coremodule.model.User;
import com.example.coremodule.util.Background;
import com.example.coremodule.util.UiUtil;

import java.util.List;

/** Admin-only screen: list all users and change their roles. */
public class AdminFragment extends Fragment {
    private UserAdapter adapter;
    private TextView tvMessage;

    public AdminFragment() {
        super(R.layout.fragment_admin);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        User me = CoreApp.auth().getCurrentUser();
        if (me == null) {
            return;
        }
        tvMessage = view.findViewById(R.id.tv_message);

        adapter = new UserAdapter(me.getId(), this::toggleRole);
        RecyclerView list = view.findViewById(R.id.list_users);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);

        reload();
    }

    private void reload() {
        Background.run(this, () -> CoreApp.auth().listUsers(), (users, error) -> {
            if (error != null) {
                UiUtil.error(tvMessage, UiUtil.messageOf(error));
            } else {
                adapter.setUsers(users);
            }
        });
    }

    private void toggleRole(User user) {
        final String username = user.getUsername();
        final Role newRole = user.isAdmin() ? Role.STUDENT : Role.ADMIN;
        UiUtil.clear(tvMessage);

        Background.run(this, () -> {
            CoreApp.auth().setRole(username, newRole);
            return CoreApp.auth().listUsers();
        }, (List<User> users, Exception error) -> {
            if (error != null) {
                UiUtil.error(tvMessage, UiUtil.messageOf(error));
            } else {
                adapter.setUsers(users);
                UiUtil.success(tvMessage, getString(R.string.role_changed, username, newRole.getLabel()));
            }
        });
    }
}
