package com.aquatriage.General_Module;

import android.app.Application;

import com.aquatriage.R;
import com.aquatriage.General_Module.auth.AuthService;
import com.aquatriage.General_Module.model.Role;
import com.aquatriage.General_Module.shell.AppModule;
import com.aquatriage.General_Module.shell.ModuleRegistry;
import com.aquatriage.General_Module.storage.PrefsSessionStore;
import com.aquatriage.General_Module.storage.SqliteUserRepository;
import com.aquatriage.General_Module.ui.AdminFragment;
import com.aquatriage.General_Module.ui.HomeFragment;
import com.aquatriage.General_Module.ui.ProfileFragment;
import com.aquatriage.General_Module.util.Background;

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
        modules.register(new AppModule(HOME_ID, getString(R.string.gm_nav_home), getString(R.string.gm_home_desc),
                R.drawable.gm_ic_home, Role.STUDENT, HomeFragment::new));
        modules.register(new AppModule("profile", getString(R.string.gm_nav_profile), getString(R.string.gm_profile_desc),
                R.drawable.gm_ic_person, Role.STUDENT, ProfileFragment::new));
        modules.register(new AppModule("admin", getString(R.string.gm_nav_admin), getString(R.string.gm_admin_desc),
                R.drawable.gm_ic_people, Role.ADMIN, AdminFragment::new));

        // ---- Teammates: register your module here, for example ----
        // modules.register(new AppModule("courses", "Courses", "Browse and join courses",
        //         R.drawable.gm_ic_home, Role.STUDENT, CoursesFragment::new));
        // (The bottom bar shows up to 5 modules; any extra ones are reachable from the Home screen.)
    }
}
