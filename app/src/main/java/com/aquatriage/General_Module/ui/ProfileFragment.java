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
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.General_Module.CoreApp;
import com.aquatriage.General_Module.auth.FirestoreRoleStore;
import com.aquatriage.General_Module.model.Role;
import com.aquatriage.R;
import com.aquatriage.General_Module.model.User;
import com.aquatriage.General_Module.storage.PrefsSessionStore;
import com.aquatriage.General_Module.util.Background;
import com.aquatriage.General_Module.util.UiUtil;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.aquatriage.module4_gamification.GamificationLeaderboardStore;
import com.aquatriage.module4_gamification.GamificationScore;
import com.aquatriage.module4_gamification.LeaderboardAdapter;
import com.aquatriage.module4_gamification.LeaderboardEntry;
import com.aquatriage.module4_gamification.LeaderboardPreview;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Profile screen: avatar upload, change password, log out. Name and email are
 * read-only displays; the pencil icon on each opens an edit dialog that
 * validates input and confirms before saving.
 */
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
    private MaterialButton btnUpdate;
    private View sectionPassword;
    private UserAdapter adminUsersAdapter;
    private MaterialButton adminUsersSeeAll;
    private TextView adminUsersMessage;
    private ListenerRegistration adminUsersRegistration;
    private LeaderboardAdapter adminLeaderboardAdapter;
    private MaterialButton adminLeaderboardSeeAll;
    private TextView adminLeaderboardMessage;
    private List<User> adminUsers = Collections.emptyList();
    private ListenerRegistration adminLeaderboardRegistration;
    private List<GamificationScore> adminScores = Collections.emptyList();
    private boolean showAllAdminUsers;
    private boolean showAllAdminLeaderboard;

    /** Per-user avatar path (private app storage); survives sessions via prefs. */
    private ActivityResultLauncher<PickVisualMediaRequest> photoPicker;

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
        View adminSection = view.findViewById(R.id.admin_manage_users_section);
        if (user.isAdmin() && adminSection != null) {
            adminSection.setVisibility(View.VISIBLE);
            View leaderboardSection = view.findViewById(R.id.admin_leaderboard_section);
            if (leaderboardSection != null) {
                leaderboardSection.setVisibility(View.VISIBLE);
                adminLeaderboardMessage = view.findViewById(R.id.admin_leaderboard_message);
                adminLeaderboardSeeAll = view.findViewById(R.id.admin_leaderboard_see_all);
                adminLeaderboardSeeAll.setOnClickListener(v -> {
                    showAllAdminLeaderboard = !showAllAdminLeaderboard;
                    renderAdminLeaderboard();
                });
                RecyclerView leaderboard = view.findViewById(R.id.admin_leaderboard_list);
                leaderboard.setLayoutManager(new LinearLayoutManager(requireContext()));
                adminLeaderboardAdapter =
                        new LeaderboardAdapter(R.string.rewards_points_value);
                leaderboard.setAdapter(adminLeaderboardAdapter);
                observeAdminLeaderboard();
            }
            adminUsersMessage = view.findViewById(R.id.admin_manage_users_message);
            adminUsersSeeAll = view.findViewById(R.id.admin_manage_users_see_all);
            adminUsersSeeAll.setOnClickListener(v -> {
                showAllAdminUsers = !showAllAdminUsers;
                renderManagedUsers();
            });
            RecyclerView users = view.findViewById(R.id.admin_manage_users_list);
            users.setLayoutManager(new LinearLayoutManager(requireContext()));
            com.google.firebase.auth.FirebaseUser firebaseUser =
                    FirebaseAuth.getInstance().getCurrentUser();
            String currentUid = firebaseUser == null ? "" : firebaseUser.getUid();
            adminUsersAdapter = new UserAdapter(currentUid, this::toggleManagedUserRole);
            users.setAdapter(adminUsersAdapter);
            observeManagedUsers();
        }

        // Photo upload: system photo picker (no storage permission needed),
        // then an in-app round cropper before anything is saved.
        photoPicker = registerForActivityResult(
                new ActivityResultContracts.PickVisualMedia(), uri -> {
                    if (uri != null) {
                        showCropDialog(uri, user);
                    }
                });
        view.findViewById(R.id.btn_upload_photo).setOnClickListener(v ->
                photoPicker.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));

        // Fields are read-only; the pencil end icons open the edit dialogs.
        view.findViewById(R.id.til_full_name).setOnClickListener(v -> showEditDialog(user, true));
        ((TextInputLayout) view.findViewById(R.id.til_full_name))
                .setEndIconOnClickListener(v -> showEditDialog(user, true));
        ((TextInputLayout) view.findViewById(R.id.til_email))
                .setEndIconOnClickListener(v -> showEditDialog(user, false));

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
        // Username is immutable: shown read-only, no pencil.
        ((TextInputEditText) requireView().findViewById(R.id.et_username))
                .setText(user.getUsername());
        etFullName.setText(user.getFullName());
        etEmail.setText(user.getEmail());
        // Avatar: letter fallback until a photo exists.
        String letter = user.getFullName().isEmpty() ? "?"
                : user.getFullName().substring(0, 1).toUpperCase();
        tvAvatarLetter.setText(letter);
        String savedPath = avatarPath();
        if (savedPath != null && new File(savedPath).isFile()) {
            showAvatarFile(savedPath);
        }
    }

    /**
     * Edit dialog for the pencil icons: prefilled field, inline validation, and
     * a confirm step before the change is written.
     */
    private void showEditDialog(@NonNull User user, boolean editName) {
        View dialogView = getLayoutInflater().inflate(
                R.layout.gm_dialog_edit_profile, null, false);
        TextInputLayout tilInput = dialogView.findViewById(R.id.til_edit_value);
        TextInputEditText etInput = dialogView.findViewById(R.id.et_edit_value);
        tilInput.setHint(getString(editName ? R.string.gm_full_name : R.string.gm_email));
        etInput.setText(editName ? user.getFullName() : user.getEmail());
        if (!editName) {
            etInput.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                    | android.text.InputType.TYPE_CLASS_TEXT);
        }

        new AlertDialog.Builder(requireContext())
                .setTitle(editName ? R.string.gm_edit_full_name : R.string.gm_edit_email)
                .setView(dialogView)
                .setPositiveButton(R.string.gm_save_changes, (dialog, which) -> {
                    String value = UiUtil.text(etInput).trim();
                    if (editName) {
                        if (value.isEmpty()) {
                            tilInput.setError(getString(R.string.gm_err_required));
                            return;
                        }
                        confirmAndSave(editName, value);
                    } else {
                        if (FieldValidator.email(value) != 0) {
                            tilInput.setError(getString(FieldValidator.email(value)));
                            return;
                        }
                        confirmAndSave(editName, value);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Second step of the edit flow: explicit confirmation before persisting. */
    private void confirmAndSave(boolean editName, @NonNull String value) {
        String label = getString(editName ? R.string.gm_full_name : R.string.gm_email);
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.gm_confirm_edit_title)
                .setMessage(getString(R.string.gm_confirm_edit_message, label, value))
                .setPositiveButton(R.string.gm_save_changes, (dialog, which) ->
                        Background.run(this, () -> {
                            if (editName) {
                                CoreApp.auth().updateProfile(value,
                                        CoreApp.auth().getCurrentUser().getEmail());
                            } else {
                                CoreApp.auth().updateProfile(
                                        CoreApp.auth().getCurrentUser().getFullName(), value);
                            }
                            return Boolean.TRUE;
                        }, (ok, error) -> {
                            if (error != null) {
                                UiUtil.error(tvProfileMessage, UiUtil.messageOf(error));
                            } else {
                                bindUser(CoreApp.auth().getCurrentUser());
                                UiUtil.success(tvProfileMessage, getString(R.string.gm_profile_saved));
                            }
                        }))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * Round-crop step: shows the picked photo in an interactive circular mask
     * (drag to pan, pinch to zoom); confirming writes the cropped square to
     * private storage and updates the avatar.
     */
    private void showCropDialog(@NonNull Uri uri, @NonNull User user) {
        // Copy the picked content into cache so the crop view can decode it
        File staged = new File(requireContext().getCacheDir(), "avatar_stage.jpg");
        try (InputStream in = requireContext().getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(staged)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
        } catch (Exception error) {
            UiUtil.error(tvProfileMessage, getString(R.string.gm_profile_photo_failed));
            return;
        }

        View dialogView = getLayoutInflater().inflate(R.layout.gm_dialog_crop_photo, null, false);
        RoundCropView cropView = dialogView.findViewById(R.id.round_crop_view);
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.gm_crop_title)
                .setView(dialogView)
                .setPositiveButton(R.string.gm_crop_save, (dialog, which) -> {
                    android.graphics.Bitmap cropped = cropView.cropCircle(512);
                    if (cropped != null) {
                        saveAvatarBitmap(cropped, user);
                    } else {
                        UiUtil.error(tvProfileMessage, getString(R.string.gm_profile_photo_failed));
                    }
                })
                .setNegativeButton(R.string.gm_crop_cancel, null)
                .show();
        // Set after show(): the view must be laid out before fitting the image
        cropView.post(() -> cropView.setImageFile(staged.getAbsolutePath()));
    }

    /** Writes the cropped round avatar into private storage and shows it. */
    private void saveAvatarBitmap(@NonNull android.graphics.Bitmap bitmap, @NonNull User user) {
        Background.run(this, () -> {
            // PNG keeps the transparent corners; JPEG would fill them black
            File dest = new File(requireContext().getFilesDir(),
                    "avatar_" + user.getId() + ".png");
            try (FileOutputStream out = new FileOutputStream(dest)) {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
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
        com.aquatriage.General_Module.auth.FirestoreRoleStore.signOut();
        com.aquatriage.General_Module.auth.GoogleSignInHelper.signOut(requireContext());
        Intent intent = new Intent(requireContext(),
                com.aquatriage.General_Module.ui.LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        requireActivity().finish();
    }

    private void observeManagedUsers() {
        adminUsersMessage.setText(R.string.gm_admin_users_loading);
        adminUsersRegistration = FirestoreRoleStore.observeUsers(
                new FirestoreRoleStore.UsersListener() {
                    @Override
                    public void onUsersUpdated(@NonNull List<User> users) {
                        if (!isAdded() || getView() == null || adminUsersMessage == null) return;
                        adminUsers = new ArrayList<>(users);
                        renderManagedUsers();
                        GamificationLeaderboardStore.ensureEntriesForUsers(users, error -> {
                            if (!isAdded() || getView() == null
                                    || adminLeaderboardMessage == null) return;
                            android.util.Log.e("ProfileFragment",
                                    "Failed to initialize leaderboard rows for users.", error);
                            adminLeaderboardMessage.setText(
                                    R.string.gm_admin_leaderboard_seed_error);
                        });
                        if (users.isEmpty()) {
                            adminUsersMessage.setText(R.string.gm_admin_users_empty);
                        } else {
                            adminUsersMessage.setText("");
                        }
                    }

                    @Override
                    public void onError(@NonNull Exception error) {
                        if (!isAdded() || getView() == null || adminUsersMessage == null) return;
                        android.util.Log.e("ProfileFragment",
                                "Failed to load the Firestore user directory.", error);
                        adminUsers = Collections.emptyList();
                        renderManagedUsers();
                        adminUsersMessage.setText(userDirectoryErrorMessage(error));
                    }
                });
    }

    private void renderManagedUsers() {
        if (adminUsersAdapter == null || adminUsersSeeAll == null) return;
        int visibleCount = showAllAdminUsers
                ? adminUsers.size() : Math.min(5, adminUsers.size());
        adminUsersAdapter.setUsers(adminUsers.subList(0, visibleCount));
        adminUsersSeeAll.setVisibility(adminUsers.size() > 5 ? View.VISIBLE : View.GONE);
        adminUsersSeeAll.setText(showAllAdminUsers
                ? R.string.gm_show_less : R.string.gm_see_all);
    }

    private void observeAdminLeaderboard() {
        if (adminLeaderboardMessage != null) {
            adminLeaderboardMessage.setText(R.string.gm_admin_leaderboard_loading);
        }
        adminLeaderboardRegistration = GamificationLeaderboardStore.observeScores(
                new GamificationLeaderboardStore.ScoresListener() {
                    @Override
                    public void onScoresUpdated(@NonNull List<GamificationScore> scores) {
                        if (!isAdded() || getView() == null
                                || adminLeaderboardMessage == null) return;
                        adminScores = new ArrayList<>(scores);
                        renderAdminLeaderboard();
                        if (scores.isEmpty()) {
                            adminLeaderboardMessage.setText(
                                    R.string.gm_admin_leaderboard_empty);
                        } else {
                            adminLeaderboardMessage.setText("");
                        }
                    }

                    @Override
                    public void onError(@NonNull Exception error) {
                        if (!isAdded() || getView() == null
                                || adminLeaderboardMessage == null) return;
                        android.util.Log.e("ProfileFragment",
                                "Failed to load the gamification leaderboard.", error);
                        adminScores = Collections.emptyList();
                        renderAdminLeaderboard();
                        adminLeaderboardMessage.setText(
                                R.string.gm_admin_leaderboard_error);
                    }
                });
    }

    private void renderAdminLeaderboard() {
        if (adminLeaderboardAdapter == null || adminLeaderboardSeeAll == null
                || !isAdded()) return;
        List<LeaderboardEntry> entries =
                GamificationLeaderboardStore.toLeaderboardEntries(
                        requireContext(), adminScores, currentFirebaseUid());
        adminLeaderboardAdapter.setEntries(showAllAdminLeaderboard
                ? entries : LeaderboardPreview.topFive(entries));
        adminLeaderboardSeeAll.setVisibility(entries.size() > 5 ? View.VISIBLE : View.GONE);
        adminLeaderboardSeeAll.setText(showAllAdminLeaderboard
                ? R.string.gm_show_less : R.string.gm_see_all);
    }

    @Nullable
    private String currentFirebaseUid() {
        com.google.firebase.auth.FirebaseUser firebaseUser =
                FirebaseAuth.getInstance().getCurrentUser();
        return firebaseUser == null ? null : firebaseUser.getUid();
    }

    private String userDirectoryErrorMessage(@NonNull Exception error) {
        if (error instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) error).getCode()
                == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            return getString(R.string.gm_admin_users_permission_denied);
        }
        return UiUtil.messageOf(error);
    }

    @Override
    public void onDestroyView() {
        if (adminUsersRegistration != null) {
            adminUsersRegistration.remove();
            adminUsersRegistration = null;
        }
        if (adminLeaderboardRegistration != null) {
            adminLeaderboardRegistration.remove();
            adminLeaderboardRegistration = null;
        }
        adminUsersAdapter = null;
        adminUsersSeeAll = null;
        adminUsersMessage = null;
        adminLeaderboardAdapter = null;
        adminLeaderboardSeeAll = null;
        adminLeaderboardMessage = null;
        adminUsers = Collections.emptyList();
        adminScores = Collections.emptyList();
        showAllAdminUsers = false;
        showAllAdminLeaderboard = false;
        super.onDestroyView();
    }

    private void toggleManagedUserRole(@NonNull User target) {
        Role next = target.isAdmin() ? Role.STUDENT : Role.ADMIN;
        FirestoreRoleStore.updateUserRole(target.getId(), next, error -> {
            if (!isAdded() || getView() == null || adminUsersMessage == null) return;
            if (error != null) {
                android.util.Log.e("ProfileFragment", "Failed to update a Firestore user role.", error);
                adminUsersMessage.setText(userDirectoryErrorMessage(error));
            } else {
                adminUsersMessage.setText(getString(R.string.gm_role_changed,
                        target.getUsername(), next.getLabel()));
            }
        });
    }
}
