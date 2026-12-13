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

public class SignupActivity extends AppCompatActivity {
    private TextInputEditText etFullName;
    private TextInputEditText etUsername;
    private TextInputEditText etEmail;
    private TextInputEditText etPassword;
    private TextInputEditText etConfirm;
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
        btnCreate = findViewById(R.id.btn_create);
        tvMessage = findViewById(R.id.tv_message);

        btnCreate.setOnClickListener(v -> doSignup());
        etConfirm.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                doSignup();
                return true;
            }
            return false;
        });
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
    }

    private void doSignup() {
        final String fullName = UiUtil.text(etFullName);
        final String username = UiUtil.text(etUsername);
        final String email = UiUtil.text(etEmail);
        final String password = UiUtil.text(etPassword);
        final String confirm = UiUtil.text(etConfirm);
        UiUtil.clear(tvMessage);
        btnCreate.setEnabled(false);

        Background.run(this, () -> CoreApp.auth().signup(fullName, username, email, password, confirm),
                (user, error) -> {
                    btnCreate.setEnabled(true);
                    if (error != null) {
                        UiUtil.error(tvMessage, UiUtil.messageOf(error));
                    } else {
                        Intent intent = new Intent(this, MainActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                    }
                });
    }
}
