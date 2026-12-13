package com.aquatriage.General_Module.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.aquatriage.General_Module.CoreApp;
import com.aquatriage.R;
import com.aquatriage.General_Module.auth.AuthService;
import com.aquatriage.General_Module.model.User;
import com.aquatriage.General_Module.shell.AppModule;
import com.aquatriage.General_Module.shell.Navigator;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.List;

/**
 * The app shell: top bar + bottom navigation + the area where each module's screen is shown.
 * Which tabs appear depends on the logged-in user's role.
 */
public class MainActivity extends AppCompatActivity implements Navigator {
    private static final String KEY_MODULE_ID = "module_id";
    private static final int MAX_NAV_ITEMS = 5; // Material bottom bar limit

    private List<AppModule> visible;
    private int navCount;
    private String currentModuleId;
    private BottomNavigationView bottomNav;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        AuthService auth = CoreApp.auth();
        auth.restoreSession(); // matters when Android restarts the app after killing it in the background
        User user = auth.getCurrentUser();
        if (user == null) {
            goToLogin();
            return;
        }

        setContentView(R.layout.gm_activity_main);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setSubtitle(user.getFullName());

        visible = CoreApp.modules().visibleFor(user.getRole());
        navCount = Math.min(visible.size(), MAX_NAV_ITEMS);

        bottomNav = findViewById(R.id.bottom_nav);
        Menu menu = bottomNav.getMenu();
        for (int i = 0; i < navCount; i++) {
            AppModule m = visible.get(i);
            menu.add(Menu.NONE, i + 1, i, m.title).setIcon(m.iconRes);
        }
        bottomNav.setOnItemSelectedListener(item -> {
            showModule(visible.get(item.getItemId() - 1));
            return true;
        });

        if (savedInstanceState == null) {
            navigateTo(CoreApp.HOME_ID);
        } else {
            // Fragments are restored by Android; just restore the title.
            String id = savedInstanceState.getString(KEY_MODULE_ID);
            AppModule m = findModule(id);
            if (m != null) {
                currentModuleId = m.id;
                setTitle(m.title);
            }
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_MODULE_ID, currentModuleId);
    }

    @Override
    public void navigateTo(String moduleId) {
        for (int i = 0; i < visible.size(); i++) {
            AppModule m = visible.get(i);
            if (m.id.equals(moduleId)) {
                showModule(m);
                if (i < navCount) {
                    bottomNav.getMenu().getItem(i).setChecked(true);
                }
                return;
            }
        }
    }

    private void showModule(AppModule module) {
        if (module.id.equals(currentModuleId)) {
            return;
        }
        currentModuleId = module.id;
        setTitle(module.title);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, module.factory.get(), module.id)
                .commit();
    }

    private AppModule findModule(String id) {
        if (id == null) {
            return null;
        }
        for (AppModule m : visible) {
            if (m.id.equals(id)) {
                return m;
            }
        }
        return null;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.gm_menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_logout) {
            CoreApp.auth().logout();
            goToLogin();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
