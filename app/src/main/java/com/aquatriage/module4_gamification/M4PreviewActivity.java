package com.aquatriage.module4_gamification;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.aquatriage.R;
import com.google.android.material.button.MaterialButton;

/** TEMPORARY: opens Module 4 screens for testing until the main shell exists. */
public class M4PreviewActivity extends AppCompatActivity {

    private MaterialButton dashboardTab;
    private MaterialButton rewardsTab;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.m4_activity_preview);

        dashboardTab = findViewById(R.id.m4_preview_tab_dashboard);
        rewardsTab = findViewById(R.id.m4_preview_tab_rewards);
        dashboardTab.setOnClickListener(v -> show(new CampusDashboardFragment(), true));
        rewardsTab.setOnClickListener(v -> show(new RewardsFragment(), false));

        if (savedInstanceState == null) {
            show(new CampusDashboardFragment(), true); // first launch: open Dashboard
        } else {
            // After rotation, Android restores the fragment itself; just fix the toggle
            boolean onDashboard = getSupportFragmentManager()
                    .findFragmentById(R.id.m4_preview_container) instanceof CampusDashboardFragment;
            updateTabs(onDashboard);
        }
    }

    /** Swap the screen inside the container. */
    private void show(Fragment fragment, boolean isDashboard) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.m4_preview_container, fragment)
                .commit();
        updateTabs(isDashboard);
    }

    private void updateTabs(boolean isDashboard) {
        dashboardTab.setSelected(isDashboard);
        rewardsTab.setSelected(!isDashboard);
    }
}