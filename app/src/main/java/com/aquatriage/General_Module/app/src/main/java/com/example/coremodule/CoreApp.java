package com.example.coremodule;

import android.app.Application;

import com.example.coremodule.auth.AuthService;
import com.example.coremodule.model.Role;
import com.example.coremodule.shell.AppModule;
import com.example.coremodule.shell.ModuleRegistry;
import com.example.coremodule.storage.PrefsSessionStore;
import com.example.coremodule.storage.SqliteUserRepository;
import com.example.coremodule.ui.AdminFragment;
import com.example.coremodule.ui.HomeFragment;
import com.example.coremodule.ui.ProfileFragment;
import com.example.coremodule.util.Background;

/**
 * Shared setup: creates the storage connection, the auth service and the module list
 * once, when the app starts. Every module gets what it needs from here.
 */
public class CoreApp extends Application {
    public static final String HOME_ID = "home";

    private static AuthService auth;
    private static ModuleRegistry modules;

    public static AuthService auth() {
        return auth;
    }

    public static ModuleRegistry modules() {
        return modules;
    }

    @Override
    public void onCreate() {
        super.onCreate();

        auth = new AuthService(new SqliteUserRepository(this), new PrefsSessionStore(this));
        // Runs in the background; later login attempts queue up behind it.
        Background.execute(() -> auth.ensureDefaultAdmin());

        modules = new ModuleRegistry();
        modules.register(new AppModule(HOME_ID, getString(R.string.nav_home), getString(R.string.home_desc),
                R.drawable.ic_home, Role.STUDENT, HomeFragment::new));
        modules.register(new AppModule("profile", getString(R.string.nav_profile), getString(R.string.profile_desc),
                R.drawable.ic_person, Role.STUDENT, ProfileFragment::new));
        modules.register(new AppModule("admin", getString(R.string.nav_admin), getString(R.string.admin_desc),
                R.drawable.ic_people, Role.ADMIN, AdminFragment::new));

        // ---- Teammates: register your module here, for example ----
        // modules.register(new AppModule("courses", "Courses", "Browse and join courses",
        //         R.drawable.ic_home, Role.STUDENT, CoursesFragment::new));
        // (The bottom bar shows up to 5 modules; any extra ones are reachable from the Home screen.)
    }
}
