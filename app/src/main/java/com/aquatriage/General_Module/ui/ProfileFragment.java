package com.aquatriage.General_Module.ui;

import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.aquatriage.General_Module.CoreApp;
import com.aquatriage.R;
import com.aquatriage.General_Module.model.User;
import com.aquatriage.General_Module.storage.PrefsSessionStore;
import com.aquatriage.General_Module.util.Background;
import com.aquatriage.General_Module.util.UiUtil;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Profile screen: avatar upload, edit name/email, change password, log out. */
public class ProfileFragment extends Fragment {
    private ImageView ivAvatar;
    private TextView tvAvatarLetter;
    private TextView tvFullNameDisplay;
    private TextView tvUsernameDisplay;
    private TextInputEditText etFullName;
    private TextInputEditText etEmail;
    private TextInputEditText etCurrent;
    private TextInputEditText etNew;
    private TextInputEditText etConfirm;
    private TextInputLayout tilCurrent;
    private TextInputLayout tilNew;
    private TextInputLayout tilConfirm;
    private TextView tvProfileMessage;
    private TextView tvPasswordMessage;
    private MaterialButton btnSave;
    private MaterialButton btnUpdate;
    private View sectionPassword;

    /** Per-user avatar path (private app storage); survives sessions via prefs. */
    private ActivityResultLauncher<PickVisualMediaRequest> photoPicker;
    private Uri pendingPhotoUri;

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

        ivAvatar = view.findViewById(R.id.iv_avatar);
        tvAvatarLetter = view.findViewById(R.id.tv_avatar_letter);
        tvFullNameDisplay = view.findViewById(R.id.tv_full_name_display);
        tvUsernameDisplay = view.findViewById(R.id.tv_username_display);
        etFullName = view.findViewById(R.id.et_full_name);
        etEmail = view.findViewById(R.id.et_email);
        etCurrent = view.findViewById(R.id.et_current_password);
        etNew = view.findViewById(R.id.et_new_password);
        etConfirm = view.findViewById(R.id.et_confirm);
        tvProfileMessage = view.findViewById(R.id.tv_profile_message);
        tvPasswordMessage = view.findViewById(R.id.tv_password_message);
        tilCurrent = view.findViewById(R.id.til_current_password);
        tilNew = view.findViewById(R.id.til_new_password);
        tilConfirm = view.findViewById(R.id.til_confirm);
        btnSave = view.findViewById(R.id.btn_save);
        btnUpdate = view.findViewById(R.id.btn_update_password);
        sectionPassword = view.findViewById(R.id.section_password);

        // Inline validation as focus leaves each password field (auth contract).
        watchPassword(etCurrent, tilCurrent,
                () -> UiUtil.text(etCurrent).isEmpty()
                        ? R.string.gm_err_required : 0);
        watchPassword(etNew, tilNew,
                () -> UiUtil.text(etNew).isEmpty()
                        ? R.string.gm_err_required : 0);
        watchPassword(etConfirm, tilConfirm,
                () -> FieldValidator.confirmMatch(
                        UiUtil.text(etNew), UiUtil.text(etConfirm)));

        bindUser(user);

        // Photo upload: system photo picker, no storage permission needed.
        photoPicker = registerForActivityResult(
                new ActivityResultContracts.PickVisualMedia(), uri -> {
                    if (uri != null) {
                        saveAvatar(uri, user);
                    }
                });
        view.findViewById(R.id.btn_upload_photo).setOnClickListener(v ->
                photoPicker.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));

        etFullName.setText(user.getFullName());
        etEmail.setText(user.getEmail());

        btnSave.setOnClickListener(v -> saveProfile());
        btnUpdate.setOnClickListener(v -> changePassword());
        // Change password is optional: collapsed until tapped.
        view.findViewById(R.id.btn_toggle_password).setOnClickListener(v -> {
            boolean expanding = sectionPassword.getVisibility() != View.VISIBLE;
            sectionPassword.setVisibility(expanding ? View.VISIBLE : View.GONE);
        });
        view.findViewById(R.id.btn_logout).setOnClickListener(v -> logout());
    }

    private void bindUser(User user) {
        // Header: name + @username • role
        tvFullNameDisplay.setText(user.getFullName());
        tvUsernameDisplay.setText("@" + user.getUsername() + " • "
                + user.getRole().getLabel());
        // Username is read-only everywhere: field shows it, disabled.
        ((TextInputEditText) requireView().findViewById(R.id.et_username))
                .setText(user.getUsername());
        // Avatar: letter fallback until a photo exists.
        String letter = user.getFullName().isEmpty() ? "?"
                : user.getFullName().substring(0, 1).toUpperCase();
        tvAvatarLetter.setText(letter);
        String savedPath = avatarPath();
        if (savedPath != null && new File(savedPath).isFile()) {
            showAvatarFile(savedPath);
        }
    }

    /** Copies the picked image into private storage and shows it. */
    private void saveAvatar(@NonNull Uri uri, @NonNull User user) {
        Background.run(this, () -> {
            File dest = new File(requireContext().getFilesDir(),
                    "avatar_" + user.getId() + ".jpg");
            try (InputStream in = requireContext().getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(dest)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                }
                return dest.getAbsolutePath();
            }
        }, (path, error) -> {
            if (path instanceof String && error == null) {
                ((PrefsSessionStore) store()).setAvatarPath(user.getId(), (String) path);
                showAvatarFile((String) path);
                UiUtil.success(tvProfileMessage, getString(R.string.gm_profile_photo_saved));
            } else {
                UiUtil.error(tvProfileMessage, getString(R.string.gm_profile_photo_failed));
            }
        });
    }

    private void showAvatarFile(@NonNull String path) {
        Drawable photo = Drawable.createFromPath(path);
        if (photo != null) {
            ivAvatar.setImageDrawable(photo);
            ivAvatar.setBackground(null);
            tvAvatarLetter.setVisibility(View.GONE);
        }
    }

    private PrefsSessionStore store() {
        // The session store doubles as the avatar-path holder (same prefs file).
        return new PrefsSessionStore(requireContext());
    }

    private String avatarPath() {
        User user = CoreApp.auth().getCurrentUser();
        return user == null ? null : store().getAvatarPath(user.getId());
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
                // Refresh the header to reflect the saved name.
                bindUser(CoreApp.auth().getCurrentUser());
                UiUtil.success(tvProfileMessage, getString(R.string.gm_profile_saved));
            }
        });
    }

    private void changePassword() {
        final String current = UiUtil.text(etCurrent);
        final String newPassword = UiUtil.text(etNew);
        final String confirm = UiUtil.text(etConfirm);
        UiUtil.clear(tvPasswordMessage);

        // Same inline-validation contract as the auth screens: red box + shake
        // on the offending field, specific message under it.
        int currentError = current.isEmpty()
                ? R.string.gm_err_required : 0;
        int newError = FieldValidator.password(newPassword);
        int confirmError = FieldValidator.confirmMatch(newPassword, confirm);
        boolean valid = true;
        valid &= checkPassword(tilCurrent, currentError);
        valid &= checkPassword(tilNew, newError);
        valid &= checkPassword(tilConfirm, confirmError);
        if (!valid) {
            return;
        }

        btnUpdate.setEnabled(false);

        Background.run(this, () -> {
            CoreApp.auth().changePassword(current, newPassword, confirm);
            return Boolean.TRUE;
        }, (ok, error) -> {
            btnUpdate.setEnabled(true);
            if (error != null) {
                String message = UiUtil.messageOf(error);
                String lower = message == null ? "" : message.toLowerCase();
                if (lower.contains("current")) {
                    tilCurrent.setError(message);
                    Shake.shake(requireContext(), tilCurrent);
                } else if (lower.contains("new")) {
                    tilNew.setError(message);
                    Shake.shake(requireContext(), tilNew);
                } else if (lower.contains("match") || lower.contains("confirm")) {
                    tilConfirm.setError(message);
                    Shake.shake(requireContext(), tilConfirm);
                } else {
                    UiUtil.error(tvPasswordMessage, message);
                    Shake.shake(requireContext(), tilCurrent);
                }
            } else {
                tilCurrent.setError(null);
                tilNew.setError(null);
                tilConfirm.setError(null);
                etCurrent.setText("");
                etNew.setText("");
                etConfirm.setText("");
                UiUtil.success(tvPasswordMessage, getString(R.string.gm_password_updated_short));
            }
        });
    }

    /** Sets or clears a password-field error; shakes + fails the submit when set. */
    private boolean checkPassword(@NonNull TextInputLayout layout, int errorRes) {
        if (errorRes != 0) {
            layout.setError(getString(errorRes));
            Shake.shake(requireContext(), layout);
            return false;
        }
        layout.setError(null);
        return true;
    }

    private void watchPassword(@NonNull TextInputEditText field, @NonNull TextInputLayout layout,
                               @NonNull Validation validation) {
        field.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                layout.setError(validation.errorRes() != 0
                        ? getString(validation.errorRes()) : null);
            }
        });
    }

    private interface Validation {
        @StringRes int errorRes();
    }

    private void logout() {
        CoreApp.auth().logout();
        Intent intent = new Intent(requireContext(),
                com.aquatriage.General_Module.ui.LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        requireActivity().finish();
    }
}
