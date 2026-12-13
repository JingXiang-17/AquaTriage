package com.aquatriage.General_Module.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.aquatriage.General_Module.CoreApp;
import com.aquatriage.R;
import com.aquatriage.General_Module.auth.AuthService;
import com.aquatriage.General_Module.util.Background;
import com.aquatriage.General_Module.util.UiUtil;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

/** Launcher screen. Skips straight to the app if the user is still logged in. */
public class LoginActivity extends AppCompatActivity {
    public static final String EXTRA_NOTICE = "notice";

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
        etUsername = findViewById(R.id.et_username);
        etPassword = findViewById(R.id.et_password);
        btnLogin = findViewById(R.id.btn_login);
        tvMessage = findViewById(R.id.tv_message);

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

        String notice = getIntent().getStringExtra(EXTRA_NOTICE);
        if (notice != null) {
            UiUtil.success(tvMessage, notice);
        }
    }

    private void doLogin() {
        final String username = UiUtil.text(etUsername);
        final String password = UiUtil.text(etPassword);
        UiUtil.clear(tvMessage);
        btnLogin.setEnabled(false);

        Background.run(this, () -> CoreApp.auth().login(username, password), (user, error) -> {
            btnLogin.setEnabled(true);
            if (error != null) {
                UiUtil.error(tvMessage, UiUtil.messageOf(error));
                etPassword.setText("");
            } else {
                openMain();
            }
        });
    }

    private void openMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
