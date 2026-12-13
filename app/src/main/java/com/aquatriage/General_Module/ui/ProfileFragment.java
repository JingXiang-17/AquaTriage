package com.aquatriage.General_Module.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aquatriage.General_Module.CoreApp;
import com.aquatriage.R;
import com.aquatriage.General_Module.model.User;
import com.aquatriage.General_Module.util.Background;
import com.aquatriage.General_Module.util.UiUtil;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

/** Profile screen: edit name/email and change password. */
public class ProfileFragment extends Fragment {
    private TextInputEditText etFullName;
    private TextInputEditText etEmail;
    private TextInputEditText etCurrent;
    private TextInputEditText etNew;
    private TextInputEditText etConfirm;
    private TextView tvProfileMessage;
    private TextView tvPasswordMessage;
    private MaterialButton btnSave;
    private MaterialButton btnUpdate;

    public ProfileFragment() {
        super(R.layout.gm_fragment_profile);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        User user = CoreApp.auth().getCurrentUser();
        if (user == null) {
            return;
        }

        ((TextInputEditText) view.findViewById(R.id.et_username)).setText(user.getUsername());
        ((TextInputEditText) view.findViewById(R.id.et_role)).setText(user.getRole().getLabel());
        etFullName = view.findViewById(R.id.et_full_name);
        etEmail = view.findViewById(R.id.et_email);
        etCurrent = view.findViewById(R.id.et_current_password);
        etNew = view.findViewById(R.id.et_new_password);
        etConfirm = view.findViewById(R.id.et_confirm);
        tvProfileMessage = view.findViewById(R.id.tv_profile_message);
        tvPasswordMessage = view.findViewById(R.id.tv_password_message);
        btnSave = view.findViewById(R.id.btn_save);
        btnUpdate = view.findViewById(R.id.btn_update_password);

        etFullName.setText(user.getFullName());
        etEmail.setText(user.getEmail());

        btnSave.setOnClickListener(v -> saveProfile());
        btnUpdate.setOnClickListener(v -> changePassword());
    }

    private void saveProfile() {
        final String fullName = UiUtil.text(etFullName);
        final String email = UiUtil.text(etEmail);
        UiUtil.clear(tvProfileMessage);
        btnSave.setEnabled(false);

        Background.run(this, () -> {
            CoreApp.auth().updateProfile(fullName, email);
            return Boolean.TRUE;
        }, (ok, error) -> {
            btnSave.setEnabled(true);
            if (error != null) {
                UiUtil.error(tvProfileMessage, UiUtil.messageOf(error));
            } else {
                UiUtil.success(tvProfileMessage, getString(R.string.gm_profile_saved));
            }
        });
    }

    private void changePassword() {
        final String current = UiUtil.text(etCurrent);
        final String newPassword = UiUtil.text(etNew);
        final String confirm = UiUtil.text(etConfirm);
        UiUtil.clear(tvPasswordMessage);
        btnUpdate.setEnabled(false);

        Background.run(this, () -> {
            CoreApp.auth().changePassword(current, newPassword, confirm);
            return Boolean.TRUE;
        }, (ok, error) -> {
            btnUpdate.setEnabled(true);
            if (error != null) {
                UiUtil.error(tvPasswordMessage, UiUtil.messageOf(error));
            } else {
                etCurrent.setText("");
                etNew.setText("");
                etConfirm.setText("");
                UiUtil.success(tvPasswordMessage, getString(R.string.gm_password_updated_short));
            }
        });
    }
}
