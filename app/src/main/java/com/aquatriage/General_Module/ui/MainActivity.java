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
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.List;

/**
 * The app shell: top bar + bottom navigation + the area where each module's screen is shown.
 * Which tabs appear depends on the logged-in user's role.
 */
public class MainActivity extends AppCompatActivity implements Navigator {
    public static final String EXTRA_FIRESTORE_ROLE = "firestore_role";
    public static final String EXTRA_DEPARTMENT = "firestore_department";
    private static final String KEY_MODULE_ID = "module_id";
    private static final int MAX_NAV_ITEMS = 5; // Material bottom bar limit

    private List<AppModule> visible;
    private int navCount;
    private String currentModuleId;
    private BottomNavigationView bottomNav;
    private String firestoreRole;
    private String department;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        AuthService auth = CoreApp.auth();
        auth.restoreSession(); // matters when Android restarts the app after killing it in the background
        User user = auth.getCurrentUser();
        com.aquatriage.General_Module.storage.PrefsSessionStore sessionStore =
                new com.aquatriage.General_Module.storage.PrefsSessionStore(this);
        firestoreRole = getIntent().getStringExtra(EXTRA_FIRESTORE_ROLE);
        department = getIntent().getStringExtra(EXTRA_DEPARTMENT);
        // Cold-start session restore: the login flow routed us once; remember it.
        if (!isKnownRole(firestoreRole) && user != null) {
            firestoreRole = sessionStore.getLastRole();
            if (department == null || department.trim().isEmpty()) {
                department = sessionStore.getLastDepartment();
            }
        }
        if (user == null || !isKnownRole(firestoreRole)) {
            android.widget.Toast.makeText(this, R.string.gm_role_load_failed, android.widget.Toast.LENGTH_LONG).show();
            auth.logout();
            com.aquatriage.General_Module.auth.FirestoreRoleStore.signOut();
            goToLogin();
            return;
        }
        if (department == null) department = "";
        department = department.trim();
        sessionStore.setLastSession(firestoreRole, department);

        // Module 2: duplicate check and Me Too use live Firestore reports
        com.aquatriage.module2_priority.TicketRepository previous =
                com.aquatriage.module2_priority.TicketRepositoryProvider.get();
        if (previous instanceof com.aquatriage.module2_priority.FirestoreTicketRepository) {
            com.google.firebase.firestore.ListenerRegistration old =
                    ((com.aquatriage.module2_priority.FirestoreTicketRepository) previous).getRegistration();
            if (old != null) old.remove();
        }
        com.aquatriage.module2_priority.TicketRepositoryProvider.set(
                new com.aquatriage.module2_priority.FirestoreTicketRepository(this));

        setContentView(R.layout.gm_activity_main);

        com.aquatriage.General_Module.model.Role shellRole = roleForShell(firestoreRole);
        // Keep the profile screen's in-memory role label aligned with the authoritative Firestore value.
        user.setRole(shellRole);
        visible = CoreApp.modules().visibleFor(shellRole);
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
            navigateTo(CoreApp.modules().initialFor(shellRole, CoreApp.HOME_ID).id);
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
                .setCustomAnimations(
                        R.anim.fade_through_enter, R.anim.fade_through_exit,
                        R.anim.fade_through_enter, R.anim.fade_through_exit)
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
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_logout) {
            CoreApp.auth().logout();
            com.aquatriage.General_Module.auth.FirestoreRoleStore.signOut();
            com.aquatriage.General_Module.auth.GoogleSignInHelper.signOut(this);
            goToLogin();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @NonNull
    public String getAdminDepartment() {
        return department == null ? "" : department.trim();
    }

    private static boolean isKnownRole(String role) {
        return "student".equals(role) || "staff".equals(role) || "admin".equals(role);
    }

    private static com.aquatriage.General_Module.model.Role roleForShell(String role) {
        if ("admin".equals(role)) return com.aquatriage.General_Module.model.Role.ADMIN;
        if ("staff".equals(role)) return com.aquatriage.General_Module.model.Role.STAFF;
        return com.aquatriage.General_Module.model.Role.STUDENT;
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
