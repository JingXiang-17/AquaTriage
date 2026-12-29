package com.aquatriage.General_Module.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;

import com.aquatriage.General_Module.CoreApp;
import com.aquatriage.General_Module.auth.FirestoreRoleStore;
import com.aquatriage.General_Module.auth.GoogleSignInHelper;
import com.aquatriage.R;
import com.aquatriage.General_Module.auth.AuthService;
import com.aquatriage.General_Module.util.Background;
import com.aquatriage.General_Module.util.UiUtil;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Launcher screen. Skips straight to the app if the user is still logged in. */
public class LoginActivity extends AppCompatActivity {
    public static final String EXTRA_NOTICE = "notice";

    private TextInputLayout tilUsername;
    private TextInputLayout tilPassword;
    private TextInputEditText etUsername;
    private TextInputEditText etPassword;
    private MaterialButton btnLogin;
    private android.widget.ProgressBar loginSpinner;
    private TextView tvMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        AuthService auth = CoreApp.auth();
        auth.restoreSession();
        com.google.firebase.auth.FirebaseUser firebaseUser =
                com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        boolean resumeAccount = firebaseUser != null && !firebaseUser.isAnonymous();
        if (resumeAccount && !auth.isLoggedIn()) {
            try {
                auth.loginWithFirebase(firebaseUser.getEmail());
            } catch (Exception error) {
                FirestoreRoleStore.signOut();
                resumeAccount = false;
            }
        } else if (!resumeAccount && auth.isLoggedIn()) {
            // Reauthenticate older local-only sessions so role checks use an account UID.
            auth.logout();
        }

        setContentView(R.layout.gm_activity_login);
        tilUsername = findViewById(R.id.til_username);
        tilPassword = findViewById(R.id.til_password);
        etUsername = findViewById(R.id.et_username);
        etPassword = findViewById(R.id.et_password);
        btnLogin = findViewById(R.id.btn_login);
        loginSpinner = findViewById(R.id.login_spinner);
        tvMessage = findViewById(R.id.tv_message);

        // README: validate inline as focus moves between fields, not only on submit.
        watchField(etUsername, tilUsername, () -> FieldValidator.usernameOrEmail(UiUtil.text(etUsername)));
        watchField(etPassword, tilPassword, () -> FieldValidator.password(UiUtil.text(etPassword)));

        btnLogin.setOnClickListener(v -> doLogin());
        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                doLogin();
                return true;
            }
            return false;
        });
        findViewById(R.id.btn_signup).setOnClickListener(v ->
                startActivity(new Intent(this, SignupActivity.class)));
        findViewById(R.id.btn_forgot).setOnClickListener(v ->
                startActivity(new Intent(this, ResetPasswordActivity.class)));
        findViewById(R.id.btn_google).setOnClickListener(v -> doGoogleSignIn());

        String notice = getIntent().getStringExtra(EXTRA_NOTICE);
        if (notice != null) {
            UiUtil.success(tvMessage, notice);
        }
        if (resumeAccount) {
            com.aquatriage.General_Module.model.User restoredUser = auth.getCurrentUser();
            if (restoredUser != null && restoredUser.isAdmin()) {
                routeLegacyAdminFromProfile();
            } else {
                routeByFirestoreRole();
            }
        }
    }

    /** Clears/sets the field error whenever focus leaves or the text changes. */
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
                // Re-validate as the user fixes an already-flagged field.
                if (layout.getError() != null) {
                    applyError(layout, validation.errorRes());
                }
            }
        });
    }

    private void applyError(@NonNull TextInputLayout layout, int errorRes) {
        if (errorRes != 0) {
            layout.setError(getString(errorRes));
        } else {
            layout.setError(null);
        }
    }

    /** Busy state: fade + spinner inside the button, taps disabled. */
    private void setLoginBusy(boolean busy) {
        if (btnLogin != null) {
            btnLogin.setEnabled(!busy);
            btnLogin.setAlpha(busy ? 0.5f : 1f);
        }
        if (loginSpinner != null) {
            loginSpinner.setVisibility(busy ? android.view.View.VISIBLE : android.view.View.GONE);
        }
    }

    private void doLogin() {
        final String username = FieldValidator.trim(UiUtil.text(etUsername));
        final String password = UiUtil.text(etPassword);
        UiUtil.clear(tvMessage);

        int usernameError = FieldValidator.usernameOrEmail(username);
        int passwordError = FieldValidator.password(password);
        boolean valid = true;
        if (usernameError != 0) {
            applyError(tilUsername, usernameError);
            Shake.shake(this, tilUsername);
            valid = false;
        }
        if (passwordError != 0) {
            applyError(tilPassword, passwordError);
            Shake.shake(this, tilPassword);
            valid = false;
        }
        if (!valid) {
            return;
        }

        setLoginBusy(true);
        // Preserve the app's original username/password validation first. Firestore remains
        // the authority for the role after the account is authenticated with Firebase.
        Background.run(this, () -> CoreApp.auth().login(username, password), (localUser, localError) -> {
            if (isFinishing() || isDestroyed()) return;
            if (localError != null || localUser == null) {
                setLoginBusy(false);
                UiUtil.error(tvMessage, localError == null
                        ? getString(R.string.gm_firebase_signin_failed)
                        : UiUtil.messageOf(localError));
                Shake.shake(this, tilUsername);
                return;
            }

            FirestoreRoleStore.AuthCallback callback = new FirestoreRoleStore.AuthCallback() {
                @Override public void onSuccess(
                        @NonNull com.google.firebase.auth.FirebaseUser firebaseUser,
                        boolean newlyCreated) {
                    if (isFinishing() || isDestroyed()) return;
                    try {
                        CoreApp.auth().loginWithFirebase(firebaseUser.getEmail());
                        if (localUser.isAdmin()) routeLegacyAdminFromProfile();
                        else routeByFirestoreRole();
                    } catch (Exception error) {
                        CoreApp.auth().logout();
                        FirestoreRoleStore.signOut();
                        setLoginBusy(false);
                        UiUtil.error(tvMessage, getString(R.string.gm_firebase_signin_failed));
                    }
                }

                @Override public void onFailure(@NonNull Exception firebaseError) {
                    if (isFinishing() || isDestroyed()) return;
                    if (localUser.isAdmin()) {
                        continueLegacyAdminLogin();
                        return;
                    }
                    CoreApp.auth().logout();
                    FirestoreRoleStore.signOut();
                    setLoginBusy(false);
                    UiUtil.error(tvMessage, getString(R.string.gm_firebase_signin_failed));
                    etPassword.setText("");
                }
            };

            // The built-in admin is never auto-created as a reporter. It keeps its
            // existing admin/admin@example.com credentials and must be provisioned once
            // in Firebase Auth + users/{uid}. Reporter accounts retain automatic migration.
            if (localUser.isAdmin()) {
                FirestoreRoleStore.signInOrCreateAdminIdentity(localUser.getEmail(), password, callback);
            } else {
                FirestoreRoleStore.signInOrMigrate(
                        localUser.getEmail(), password, localUser.getFullName(),
                        localUser.getUsername(), callback);
            }
        });
    }

    /** A local admin must authenticate with Firebase before accessing cloud-backed admin tools. */
    private void continueLegacyAdminLogin() {
        if (isFinishing() || isDestroyed()) return;
        failAdminLogin(getString(R.string.gm_admin_firebase_auth_required));
    }

    /** Requires the remote profile to confirm admin privileges before opening the shell. */
    private void routeLegacyAdminFromProfile() {
        setLoginBusy(true);
        FirestoreRoleStore.readCurrentAdminProfile(new FirestoreRoleStore.ProfileCallback() {
            @Override public void onSuccess(@NonNull String role, @Nullable String department) {
                if (isFinishing() || isDestroyed()) return;
                routeLegacyAdmin(department == null ? "" : department.trim());
            }

            @Override public void onFailure(@NonNull Exception error) {
                if (isFinishing() || isDestroyed()) return;
                String message = error instanceof IllegalStateException
                        ? getString(R.string.gm_admin_profile_not_provisioned)
                        : UiUtil.messageOf(error);
                failAdminLogin(message);
            }
        });
    }

    private void failAdminLogin(@NonNull String message) {
        CoreApp.auth().logout();
        FirestoreRoleStore.signOut();
        setLoginBusy(false);
        UiUtil.error(tvMessage, message);
    }

    private void routeLegacyAdmin(@NonNull String department) {
        if (isFinishing() || isDestroyed()) return;
        new com.aquatriage.General_Module.storage.PrefsSessionStore(this)
                .setLastSession("admin", department);
        Intent intent = new Intent(LoginActivity.this, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_FIRESTORE_ROLE, "admin");
        intent.putExtra(MainActivity.EXTRA_DEPARTMENT, department);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    /** One-tap Google sign-in: Firebase handles the account; we mirror a local user. */
    private void doGoogleSignIn() {
        UiUtil.clear(tvMessage);
        setLoginBusy(true);
        new GoogleSignInHelper(this).signIn((account, error) -> {
            setLoginBusy(false);
            if (error != null || account == null) {
                UiUtil.error(tvMessage, error != null ? error : "Google sign-in was cancelled.");
                return;
            }
            boolean newLocalAccount = CoreApp.auth().isEmailAvailable(account.getEmail());
            Background.run(this,
                    () -> CoreApp.auth().loginWithGoogle(account.getEmail(), account.getDisplayName()),
                    (user, authError) -> {
                        if (authError != null) {
                            FirestoreRoleStore.signOut();
                            UiUtil.error(tvMessage, UiUtil.messageOf(authError));
                        } else if (user.isAdmin()) {
                            routeLegacyAdminFromProfile();
                        } else if (newLocalAccount) {
                            com.google.firebase.auth.FirebaseUser firebaseUser =
                                    com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                            if (firebaseUser == null) {
                                FirestoreRoleStore.signOut();
                                UiUtil.error(tvMessage, getString(R.string.gm_firebase_signin_failed));
                                return;
                            }
                            FirestoreRoleStore.createReporterProfile(firebaseUser,
                                    account.getDisplayName() == null ? account.getEmail() : account.getDisplayName(),
                                    user.getUsername(),
                                    profileError -> {
                                        if (isFinishing() || isDestroyed()) return;
                                        if (profileError != null) {
                                            CoreApp.auth().logout();
                                            FirestoreRoleStore.signOut();
                                            UiUtil.error(tvMessage, getString(R.string.gm_role_load_failed));
                                        } else {
                                            routeByFirestoreRole();
                                        }
                                    });
                        } else {
                            routeByFirestoreRole();
                        }
                    });
        });
    }

    private interface Validation {
        @StringRes int errorRes();
    }

    private void routeByFirestoreRole() {
        setLoginBusy(true);
        FirestoreRoleStore.readCurrentProfile(new FirestoreRoleStore.ProfileCallback() {
            @Override public void onSuccess(@NonNull String role, @Nullable String department) {
                if (isFinishing() || isDestroyed()) return;
                // Remember for cold-start session restore (incl. admin role)
                new com.aquatriage.General_Module.storage.PrefsSessionStore(LoginActivity.this)
                        .setLastSession(role, department);
                Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                intent.putExtra(MainActivity.EXTRA_FIRESTORE_ROLE, role);
                intent.putExtra(MainActivity.EXTRA_DEPARTMENT, department == null ? "" : department.trim());
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }

            @Override public void onFailure(@NonNull Exception error) {
                if (isFinishing() || isDestroyed()) return;
                CoreApp.auth().logout();
                FirestoreRoleStore.signOut();
                setLoginBusy(false);
                String message = error.getMessage();
                android.widget.Toast.makeText(LoginActivity.this,
                        TextUtils.isEmpty(message) ? getString(R.string.gm_role_load_failed) : message,
                        android.widget.Toast.LENGTH_LONG).show();
                if (tvMessage != null) UiUtil.error(tvMessage, getString(R.string.gm_role_load_failed));
            }
        });
    }
}
