package com.aquatriage.General_Module.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.aquatriage.General_Module.CoreApp;
import com.aquatriage.R;
import com.aquatriage.General_Module.util.Background;
import com.aquatriage.General_Module.util.UiUtil;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

public class ResetPasswordActivity extends AppCompatActivity {
    private TextInputEditText etUsername;
    private TextInputEditText etEmail;
    private TextInputEditText etNewPassword;
    private TextInputEditText etConfirm;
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
        btnReset = findViewById(R.id.btn_reset);
        tvMessage = findViewById(R.id.tv_message);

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

    private void doReset() {
        final String username = UiUtil.text(etUsername);
        final String email = UiUtil.text(etEmail);
        final String newPassword = UiUtil.text(etNewPassword);
        final String confirm = UiUtil.text(etConfirm);
        UiUtil.clear(tvMessage);
        btnReset.setEnabled(false);

        Background.run(this, () -> {
            CoreApp.auth().resetPassword(username, email, newPassword, confirm);
            return Boolean.TRUE;
        }, (ok, error) -> {
            btnReset.setEnabled(true);
            if (error != null) {
                UiUtil.error(tvMessage, UiUtil.messageOf(error));
            } else {
                Intent intent = new Intent(this, LoginActivity.class);
                intent.putExtra(LoginActivity.EXTRA_NOTICE, getString(R.string.gm_password_updated));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
        });
    }
}
