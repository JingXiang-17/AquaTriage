package com.aquatriage.General_Module.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;

import com.aquatriage.General_Module.CoreApp;
import com.aquatriage.General_Module.auth.FirebaseSession;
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
    private TextView tvMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        AuthService auth = CoreApp.auth();
        auth.restoreSession();
        if (auth.isLoggedIn()) {
            openMain();
            return;
        }

        setContentView(R.layout.gm_activity_login);
        tilUsername = findViewById(R.id.til_username);
        tilPassword = findViewById(R.id.til_password);
        etUsername = findViewById(R.id.et_username);
        etPassword = findViewById(R.id.et_password);
        btnLogin = findViewById(R.id.btn_login);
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

        btnLogin.setEnabled(false);
        Background.run(this, () -> CoreApp.auth().login(username, password), (user, error) -> {
            btnLogin.setEnabled(true);
            if (error != null) {
                // Route to the specific field where mappable; card message otherwise.
                String message = UiUtil.messageOf(error);
                if (message != null && message.toLowerCase().contains("username")) {
                    tilUsername.setError(message);
                    Shake.shake(this, tilUsername);
                } else {
                    UiUtil.error(tvMessage, message);
                    Shake.shake(this, tilPassword);
                }
                etPassword.setText("");
            } else {
                // Invisible Firebase session for reporting; never blocks the login.
                FirebaseSession.ensureSignedIn(this, null);
                openMain();
            }
        });
    }

    /** One-tap Google sign-in: Firebase handles the account; we mirror a local user. */
    private void doGoogleSignIn() {
        UiUtil.clear(tvMessage);
        btnLogin.setEnabled(false);
        new GoogleSignInHelper(this).signIn((account, error) -> {
            btnLogin.setEnabled(true);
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
                            openMain();
                        }
                    });
        });
    }

    private interface Validation {
        @StringRes int errorRes();
    }

    private void openMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
