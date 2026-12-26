package com.aquatriage.General_Module;

import android.app.Application;

import com.aquatriage.R;
import com.aquatriage.General_Module.auth.AuthService;
import com.aquatriage.General_Module.auth.FirebaseSession;
import com.aquatriage.General_Module.model.Role;
import com.aquatriage.General_Module.shell.AppModule;
import com.aquatriage.General_Module.shell.ModuleRegistry;
import com.aquatriage.General_Module.storage.PrefsSessionStore;
import com.aquatriage.General_Module.storage.SqliteUserRepository;
import com.aquatriage.General_Module.ui.HomeFragment;
import com.aquatriage.General_Module.ui.ProfileFragment;
import com.aquatriage.General_Module.ui.AdminFragment;
import com.aquatriage.General_Module.util.Background;
import com.aquatriage.module2_priority.AdminQueueFragment;
import com.aquatriage.module3_tracking.ui.myreports.MyReportsFragment;
import com.aquatriage.module4_gamification.AdminStatsFragment;
import com.aquatriage.module4_gamification.CampusDashboardFragment;
import com.aquatriage.module4_gamification.RewardsFragment;
import com.aquatriage.module5_flood.FloodWeatherJobService;
import com.aquatriage.module5_flood.FloodZonesOverviewFragment;

import java.util.EnumSet;

/**
 * Shared setup: creates the storage connection, the auth service and the module list
 * once, when the app starts. Every module gets what it needs from here.
 */
public class CoreApp extends Application {
    public static final String HOME_ID = "home";
    public static final String MY_REPORTS_ID = "my_reports";

    private static final int FLOOD_WEATHER_JOB_ID = 5100;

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

        // Light mode only: flood report cards and gm_ layouts have no dark tokens,
        // so DayNight produced unreadable cards. The base theme is Light too.
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
                androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO);

        auth = new AuthService(new SqliteUserRepository(this), new PrefsSessionStore(this));
        // Runs in the background; later login attempts queue up behind it.
        Background.execute(() -> auth.ensureDefaultAdmin());
        // Invisible anonymous Firebase session for modules 1/3; retries on every app start.
        Background.execute(() -> FirebaseSession.ensureSignedIn(this, null));
        // 15-minute background weather poll (README Module 5): refreshes risk and
        // dispatches alerts without opening the flood dashboard.
        scheduleFloodWeatherPoll();

        // Student shell: Home / Dashboard / My Reports / Rewards / Profile (NAVIGATION.md §3)
        // Admin shell: Queue / Map / Stats / Profile / Admin (NAVIGATION.md §6 + user management)
        // Registration order is the tab order per role.
        modules = new ModuleRegistry();
        modules.register(new AppModule(HOME_ID, getString(R.string.gm_nav_home), getString(R.string.gm_home_desc),
                R.drawable.gm_ic_home, Role.STUDENT, HomeFragment::new));
        modules.register(new AppModule("dashboard", getString(R.string.gm_nav_dashboard), getString(R.string.gm_dashboard_desc),
                R.drawable.gm_ic_dashboard, Role.STUDENT, CampusDashboardFragment::new));
        modules.register(new AppModule(MY_REPORTS_ID, getString(R.string.gm_nav_my_reports), getString(R.string.gm_my_reports_desc),
                R.drawable.gm_ic_reports, Role.STUDENT, MyReportsFragment::new));
        modules.register(new AppModule("rewards", getString(R.string.gm_nav_rewards), getString(R.string.gm_rewards_desc),
                R.drawable.gm_ic_rewards, Role.STUDENT, RewardsFragment::new));
        modules.register(new AppModule("queue", getString(R.string.gm_nav_queue), getString(R.string.gm_queue_desc),
                R.drawable.gm_ic_queue, Role.ADMIN, AdminQueueFragment::new));
        modules.register(new AppModule("map", getString(R.string.gm_nav_map), getString(R.string.gm_map_desc),
                R.drawable.gm_ic_map, Role.ADMIN, FloodZonesOverviewFragment::new));
        modules.register(new AppModule("stats", getString(R.string.gm_nav_stats), getString(R.string.gm_stats_desc),
                R.drawable.gm_ic_stats, Role.ADMIN, AdminStatsFragment::new));
        modules.register(new AppModule("profile", getString(R.string.gm_nav_profile), getString(R.string.gm_profile_desc),
                R.drawable.gm_ic_person, EnumSet.of(Role.STUDENT, Role.ADMIN), ProfileFragment::new));
        modules.register(new AppModule("admin", getString(R.string.gm_nav_admin), getString(R.string.gm_admin_desc),
                R.drawable.gm_ic_people, Role.ADMIN, AdminFragment::new));
    }

    /**
     * Idempotent: scheduling with the same job id replaces any previous job, so
     * this is safe to call on every app start. A scheduling failure must never
     * crash app start — the dashboard's foreground refresh still works without it.
     */
    private void scheduleFloodWeatherPoll() {
        try {
            android.app.job.JobScheduler scheduler =
                    (android.app.job.JobScheduler) getSystemService(JOB_SCHEDULER_SERVICE);
            if (scheduler == null) {
                return;
            }
            android.app.job.JobInfo job = new android.app.job.JobInfo.Builder(
                    FLOOD_WEATHER_JOB_ID,
                    new android.content.ComponentName(this, FloodWeatherJobService.class))
                    .setPeriodic(java.util.concurrent.TimeUnit.MINUTES.toMillis(15))
                    .setPersisted(true)
                    .setRequiredNetworkType(android.app.job.JobInfo.NETWORK_TYPE_ANY)
                    .build();
            scheduler.schedule(job);
        } catch (Exception error) {
            android.util.Log.w("AquaTriage-Core", "Flood weather job could not be scheduled.", error);
        }
    }
}
