package com.aquatriage.General_Module.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;

import com.aquatriage.General_Module.CoreApp;
import com.aquatriage.General_Module.auth.FirestoreRoleStore;
import com.aquatriage.General_Module.auth.GoogleSignInHelper;
import com.aquatriage.R;
import com.aquatriage.General_Module.util.Background;
import com.aquatriage.General_Module.util.UiUtil;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class SignupActivity extends AppCompatActivity {
    private TextInputEditText etFullName;
    private TextInputEditText etUsername;
    private TextInputEditText etEmail;
    private TextInputEditText etPassword;
    private TextInputEditText etConfirm;
    private TextInputLayout tilFullName;
    private TextInputLayout tilUsername;
    private TextInputLayout tilEmail;
    private TextInputLayout tilPassword;
    private TextInputLayout tilConfirm;
    private MaterialButton btnCreate;
    private TextView tvMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.gm_activity_signup);

        etFullName = findViewById(R.id.et_full_name);
        etUsername = findViewById(R.id.et_username);
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        etConfirm = findViewById(R.id.et_confirm);
        tilFullName = findViewById(R.id.til_full_name);
        tilUsername = findViewById(R.id.til_username);
        tilEmail = findViewById(R.id.til_email);
        tilPassword = findViewById(R.id.til_password);
        tilConfirm = findViewById(R.id.til_confirm);
        btnCreate = findViewById(R.id.btn_create);
        tvMessage = findViewById(R.id.tv_message);

        // README: flag invalid fields inline as the user moves between them.
        watchField(etFullName, tilFullName,
                () -> FieldValidator.required(UiUtil.text(etFullName)));
        watchField(etUsername, tilUsername,
                () -> FieldValidator.username(UiUtil.text(etUsername)));
        watchField(etEmail, tilEmail,
                () -> FieldValidator.email(UiUtil.text(etEmail)));
        watchField(etPassword, tilPassword,
                () -> FieldValidator.password(UiUtil.text(etPassword)));
        watchField(etConfirm, tilConfirm,
                () -> FieldValidator.confirmMatch(
                        UiUtil.text(etPassword), UiUtil.text(etConfirm)));

        // Instant availability feedback while typing: the probes are index-backed
        // lookups, so a check per keystroke is effectively free.
        etUsername.addTextChangedListener(new android.text.TextWatcher() {
            private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
            private Runnable pending;

            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable text) {
                if (pending != null) handler.removeCallbacks(pending);
                String value = text.toString().trim();
                if (value.isEmpty()) {
                    tilUsername.setHelperText(null);
                    return;
                }
                // 250ms debounce: probe once typing pauses, not every keystroke.
                pending = () -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (CoreApp.auth().isUsernameAvailable(value)) {
                        tilUsername.setHelperText(getString(R.string.gm_username_available));
                        tilUsername.setError(null);
                    } else if (FieldValidator.username(value) == 0) {
                        tilUsername.setError(getString(R.string.gm_username_taken));
                    } else {
                        tilUsername.setHelperText(null);
                    }
                };
                handler.postDelayed(pending, 250);
            }
        });
        etEmail.addTextChangedListener(new android.text.TextWatcher() {
            private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
            private Runnable pending;

            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable text) {
                if (pending != null) handler.removeCallbacks(pending);
                String value = text.toString().trim();
                if (value.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(value).matches()) {
                    tilEmail.setHelperText(null);
                    return;
                }
                pending = () -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (CoreApp.auth().isEmailAvailable(value)) {
                        tilEmail.setHelperText(getString(R.string.gm_email_available));
                        tilEmail.setError(null);
                    } else {
                        tilEmail.setError(getString(R.string.gm_email_taken));
                    }
                };
                handler.postDelayed(pending, 250);
            }
        });

        btnCreate.setOnClickListener(v -> doSignup());
        findViewById(R.id.btn_google).setOnClickListener(v -> doGoogleSignIn());
        etConfirm.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                doSignup();
                return true;
            }
            return false;
        });
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
    }

    private void watchField(@NonNull TextInputEditText field, @NonNull TextInputLayout layout,
                            @NonNull Validation validation) {
        field.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                applyError(layout, validation.errorRes());
            }
        });
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                if (layout.getError() != null) {
                    applyError(layout, validation.errorRes());
                }
                // The confirm field depends on the password field too.
                if (field == etPassword && tilConfirm.getError() != null) {
                    applyError(tilConfirm, FieldValidator.confirmMatch(
                            UiUtil.text(etPassword), UiUtil.text(etConfirm)));
                }
            }
        });
    }

    private void applyError(@NonNull TextInputLayout layout, int errorRes) {
        layout.setError(errorRes != 0 ? getString(errorRes) : null);
    }

    private void doSignup() {
        final String fullName = FieldValidator.trim(UiUtil.text(etFullName));
        final String username = FieldValidator.trim(UiUtil.text(etUsername));
        final String email = FieldValidator.trim(UiUtil.text(etEmail));
        final String password = UiUtil.text(etPassword);
        final String confirm = UiUtil.text(etConfirm);
        UiUtil.clear(tvMessage);

        boolean valid = true;
        valid &= checkField(tilFullName, FieldValidator.required(fullName));
        valid &= checkField(tilUsername, FieldValidator.username(username));
        valid &= checkField(tilEmail, FieldValidator.email(email));
        valid &= checkField(tilPassword, FieldValidator.password(password));
        valid &= checkField(tilConfirm, FieldValidator.confirmMatch(password, confirm));
        if (!valid) {
            return;
        }

        btnCreate.setEnabled(false);
        Background.run(this, () -> CoreApp.auth().signup(fullName, username, email, password, confirm),
                (user, error) -> {
                    btnCreate.setEnabled(true);
                    if (error != null) {
                        routeError(UiUtil.messageOf(error));
                    } else {
                        FirestoreRoleStore.signInOrMigrate(
                                user.getEmail(), password, fullName, user.getUsername(),
                                new FirestoreRoleStore.AuthCallback() {
                                    @Override public void onSuccess(
                                            @NonNull com.google.firebase.auth.FirebaseUser firebaseUser,
                                            boolean newlyCreated) {
                                        FirestoreRoleStore.createReporterProfile(
                                                firebaseUser, fullName, user.getUsername(), profileError -> {
                                            if (isFinishing() || isDestroyed()) return;
                                            if (profileError != null) {
                                                finishSignupWithError(profileError);
                                                return;
                                            }
                                            CoreApp.auth().logout();
                                            FirestoreRoleStore.signOut();
                                            GoogleSignInHelper.signOut(SignupActivity.this);
                                            Toast.makeText(SignupActivity.this, R.string.gm_account_created,
                                                    Toast.LENGTH_LONG).show();
                                            Intent intent = new Intent(SignupActivity.this, LoginActivity.class);
                                            intent.putExtra(LoginActivity.EXTRA_NOTICE,
                                                    getString(R.string.gm_account_created_notice));
                                            startActivity(intent);
                                            finish();
                                        });
                                    }

                                    @Override public void onFailure(@NonNull Exception firebaseError) {
                                        if (isFinishing() || isDestroyed()) return;
                                        finishSignupWithError(firebaseError);
                                    }
                                });
                    }
                });
    }

    /** One-tap Google sign-up: same flow as login — creates the local user on first use. */
    private void doGoogleSignIn() {
        UiUtil.clear(tvMessage);
        btnCreate.setEnabled(false);
        new GoogleSignInHelper(this).signIn((account, error) -> {
            btnCreate.setEnabled(true);
            if (error != null || account == null) {
                UiUtil.error(tvMessage, error != null ? error : "Google sign-in was cancelled.");
                return;
            }
            Background.run(this,
                    () -> CoreApp.auth().loginWithGoogle(account.getEmail(), account.getDisplayName()),
                    (user, authError) -> {
                        if (authError != null) {
                            UiUtil.error(tvMessage, UiUtil.messageOf(authError));
                        } else {
                            com.google.firebase.auth.FirebaseUser firebaseUser =
                                    com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                            if (firebaseUser == null) {
                                finishSignupWithError(new IllegalStateException("Google account is not signed in."));
                                return;
                            }
                            FirestoreRoleStore.createReporterProfile(
                                    firebaseUser, user.getFullName(), user.getUsername(), profileError -> {
                                if (isFinishing() || isDestroyed()) return;
                                if (profileError != null) {
                                    finishSignupWithError(profileError);
                                    return;
                                }
                                CoreApp.auth().logout();
                                GoogleSignInHelper.signOut(SignupActivity.this);
                                Toast.makeText(SignupActivity.this, R.string.gm_account_created, Toast.LENGTH_LONG).show();
                                Intent intent = new Intent(SignupActivity.this, LoginActivity.class);
                                intent.putExtra(LoginActivity.EXTRA_NOTICE,
                                        getString(R.string.gm_account_created_notice));
                                startActivity(intent);
                                finish();
                            });
                        }
                    });
        });
    }

    private boolean checkField(@NonNull TextInputLayout layout, int errorRes) {
        if (errorRes != 0) {
            layout.setError(getString(errorRes));
            Shake.shake(this, layout);
            return false;
        }
        layout.setError(null);
        return true;
    }

    private void finishSignupWithError(@NonNull Exception error) {
        CoreApp.auth().logout();
        FirestoreRoleStore.signOut();
        GoogleSignInHelper.signOut(this);
        Toast.makeText(this, R.string.gm_firebase_profile_setup_failed, Toast.LENGTH_LONG).show();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.putExtra(LoginActivity.EXTRA_NOTICE, getString(R.string.gm_firebase_profile_setup_failed));
        startActivity(intent);
        finish();
    }

    /** AuthService messages map to the specific offending field where possible. */
    private void routeError(@Nullable String message) {
        if (message == null) {
            return;
        }
        String lower = message.toLowerCase();
        if (lower.contains("username")) {
            tilUsername.setError(message);
            Shake.shake(this, tilUsername);
        } else if (lower.contains("email")) {
            tilEmail.setError(message);
            Shake.shake(this, tilEmail);
        } else if (lower.contains("password")) {
            tilPassword.setError(message);
            Shake.shake(this, tilPassword);
        } else {
            UiUtil.error(tvMessage, message);
            Shake.shake(this, tilPassword);
        }
    }

    private interface Validation {
        @StringRes int errorRes();
    }
}
