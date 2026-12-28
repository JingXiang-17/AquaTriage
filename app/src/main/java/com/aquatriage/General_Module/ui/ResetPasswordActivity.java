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
import com.google.firebase.auth.FirebaseAuth;
import com.aquatriage.R;
import com.aquatriage.General_Module.util.Background;
import com.aquatriage.General_Module.util.UiUtil;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class ResetPasswordActivity extends AppCompatActivity {
    private TextInputEditText etUsername;
    private TextInputEditText etNewPassword;
    private TextInputEditText etConfirm;
    private TextInputLayout tilUsername;
    private TextInputLayout tilNewPassword;
    private TextInputLayout tilConfirm;
    private MaterialButton btnReset;
    private TextView tvMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.gm_activity_reset_password);

        etUsername = findViewById(R.id.et_username);
        etNewPassword = findViewById(R.id.et_new_password);
        etConfirm = findViewById(R.id.et_confirm);
        tilUsername = findViewById(R.id.til_username);
        tilNewPassword = findViewById(R.id.til_new_password);
        tilConfirm = findViewById(R.id.til_confirm);
        btnReset = findViewById(R.id.btn_reset);
        tvMessage = findViewById(R.id.tv_message);

        // Firebase owns the password now; reset through its verified email flow.
        tilNewPassword.setVisibility(android.view.View.GONE);
        tilConfirm.setVisibility(android.view.View.GONE);
        tvMessage.setText(R.string.gm_password_reset_prompt);
        watchField(etUsername, tilUsername,
                () -> FieldValidator.usernameOrEmail(UiUtil.text(etUsername)));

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
        final String usernameOrEmail = FieldValidator.trim(UiUtil.text(etUsername));
        UiUtil.clear(tvMessage);
        int inputError = FieldValidator.usernameOrEmail(usernameOrEmail);
        if (!checkField(tilUsername, inputError)) return;

        btnReset.setEnabled(false);
        Background.run(this, () -> CoreApp.auth().resolveEmailForLogin(usernameOrEmail),
                (email, resolveError) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (resolveError != null || email == null || email.trim().isEmpty()) {
                        btnReset.setEnabled(true);
                        UiUtil.error(tvMessage, resolveError == null
                                ? getString(R.string.gm_password_reset_failed)
                                : UiUtil.messageOf(resolveError));
                        return;
                    }
                    FirebaseAuth.getInstance().sendPasswordResetEmail(email.trim())
                            .addOnCompleteListener(this, task -> {
                                if (isFinishing() || isDestroyed()) return;
                                btnReset.setEnabled(true);
                                if (!task.isSuccessful()) {
                                    UiUtil.error(tvMessage, getString(R.string.gm_password_reset_failed));
                                    return;
                                }
                                Intent intent = new Intent(this, LoginActivity.class);
                                intent.putExtra(LoginActivity.EXTRA_NOTICE,
                                        getString(R.string.gm_password_reset_link_sent));
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                startActivity(intent);
                                finish();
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

    private interface Validation {
        @StringRes int errorRes();
    }
}
