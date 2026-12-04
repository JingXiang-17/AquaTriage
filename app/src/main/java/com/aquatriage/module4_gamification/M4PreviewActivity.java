package com.aquatriage.module4_gamification;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.aquatriage.R;

/** TEMPORARY: opens Module 4 screens for testing until the main shell exists. */
public class M4PreviewActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.m4_activity_preview);

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.m4_preview_container, new RewardsFragment())
                    .commit();
        }
    }
}