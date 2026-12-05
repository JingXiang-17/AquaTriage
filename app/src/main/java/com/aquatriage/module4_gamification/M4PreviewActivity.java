package com.aquatriage.module4_gamification;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.aquatriage.R;
import com.google.android.material.button.MaterialButton;

/** TEMPORARY: opens Module 4 screens for testing until the main shells exist. */
public class M4PreviewActivity extends AppCompatActivity {

    private static final int TAB_DASHBOARD = 0;
    private static final int TAB_REWARDS = 1;
    private static final int TAB_ADMIN = 2;

    private MaterialButton dashboardTab;
    private MaterialButton rewardsTab;
    private MaterialButton adminTab;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.m4_activity_preview);

        dashboardTab = findViewById(R.id.m4_preview_tab_dashboard);
        rewardsTab = findViewById(R.id.m4_preview_tab_rewards);
        adminTab = findViewById(R.id.m4_preview_tab_admin);
        dashboardTab.setOnClickListener(v -> showTab(TAB_DASHBOARD));
        rewardsTab.setOnClickListener(v -> showTab(TAB_REWARDS));
        adminTab.setOnClickListener(v -> showTab(TAB_ADMIN));

        if (savedInstanceState == null) {
            showTab(TAB_DASHBOARD); // first launch
        } else {
            updateTabs(currentTab()); // after rotation, Android restores the fragment itself
        }
    }

    private void showTab(int tab) {
        Fragment fragment;
        if (tab == TAB_REWARDS) {
            fragment = new RewardsFragment();
        } else if (tab == TAB_ADMIN) {
            fragment = new AdminStatsFragment();
        } else {
            fragment = new CampusDashboardFragment();
        }
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.m4_preview_container, fragment)
                .commit();
        updateTabs(tab);
    }

    /** Works out which tab is showing from the fragment in the container. */
    private int currentTab() {
        Fragment shown = getSupportFragmentManager().findFragmentById(R.id.m4_preview_container);
        if (shown instanceof RewardsFragment) {
            return TAB_REWARDS;
        } else if (shown instanceof AdminStatsFragment) {
            return TAB_ADMIN;
        }
        return TAB_DASHBOARD;
    }

    private void updateTabs(int tab) {
        dashboardTab.setSelected(tab == TAB_DASHBOARD);
        rewardsTab.setSelected(tab == TAB_REWARDS);
        adminTab.setSelected(tab == TAB_ADMIN);
    }
}