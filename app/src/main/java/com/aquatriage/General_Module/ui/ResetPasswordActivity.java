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
import com.aquatriage.R;
import com.aquatriage.General_Module.util.Background;
import com.aquatriage.General_Module.util.UiUtil;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class ResetPasswordActivity extends AppCompatActivity {
    private TextInputEditText etUsername;
    private TextInputEditText etEmail;
    private TextInputEditText etNewPassword;
    private TextInputEditText etConfirm;
    private TextInputLayout tilUsername;
    private TextInputLayout tilEmail;
    private TextInputLayout tilNewPassword;
    private TextInputLayout tilConfirm;
    private MaterialButton btnReset;
    private TextView tvMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.gm_activity_reset_password);

        etUsername = findViewById(R.id.et_username);
        etEmail = findViewById(R.id.et_email);
        etNewPassword = findViewById(R.id.et_new_password);
        etConfirm = findViewById(R.id.et_confirm);
        tilUsername = findViewById(R.id.til_username);
        tilEmail = findViewById(R.id.til_email);
        tilNewPassword = findViewById(R.id.til_new_password);
        tilConfirm = findViewById(R.id.til_confirm);
        btnReset = findViewById(R.id.btn_reset);
        tvMessage = findViewById(R.id.tv_message);

        // README: flag invalid fields inline as the user moves between them.
        watchField(etUsername, tilUsername,
                () -> FieldValidator.username(UiUtil.text(etUsername)));
        watchField(etEmail, tilEmail,
                () -> FieldValidator.email(UiUtil.text(etEmail)));
        watchField(etNewPassword, tilNewPassword,
                () -> FieldValidator.password(UiUtil.text(etNewPassword)));
        watchField(etConfirm, tilConfirm,
                () -> FieldValidator.confirmMatch(
                        UiUtil.text(etNewPassword), UiUtil.text(etConfirm)));

        btnReset.setOnClickListener(v -> doReset());
        etConfirm.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                doReset();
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
            }
        });
    }

    private void applyError(@NonNull TextInputLayout layout, int errorRes) {
        layout.setError(errorRes != 0 ? getString(errorRes) : null);
    }

    private void doReset() {
        final String username = FieldValidator.trim(UiUtil.text(etUsername));
        final String email = FieldValidator.trim(UiUtil.text(etEmail));
        final String newPassword = UiUtil.text(etNewPassword);
        final String confirm = UiUtil.text(etConfirm);
        UiUtil.clear(tvMessage);

        boolean valid = true;
        valid &= checkField(tilUsername, FieldValidator.username(username));
        valid &= checkField(tilEmail, FieldValidator.email(email));
        valid &= checkField(tilNewPassword, FieldValidator.password(newPassword));
        valid &= checkField(tilConfirm, FieldValidator.confirmMatch(newPassword, confirm));
        if (!valid) {
            return;
        }

        btnReset.setEnabled(false);
        Background.run(this, () -> {
            CoreApp.auth().resetPassword(username, email, newPassword, confirm);
            return Boolean.TRUE;
        }, (ok, error) -> {
            btnReset.setEnabled(true);
            if (error != null) {
                String message = UiUtil.messageOf(error);
                String lower = message == null ? "" : message.toLowerCase();
                if (lower.contains("username") || lower.contains("account")) {
                    tilUsername.setError(message);
                    Shake.shake(this, tilUsername);
                } else if (lower.contains("email")) {
                    tilEmail.setError(message);
                    Shake.shake(this, tilEmail);
                } else if (lower.contains("password")) {
                    tilNewPassword.setError(message);
                    Shake.shake(this, tilNewPassword);
                } else {
                    UiUtil.error(tvMessage, message);
                }
            } else {
                Intent intent = new Intent(this, LoginActivity.class);
                intent.putExtra(LoginActivity.EXTRA_NOTICE, getString(R.string.gm_password_updated));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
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

    private interface Validation {
        @StringRes int errorRes();
    }
}
