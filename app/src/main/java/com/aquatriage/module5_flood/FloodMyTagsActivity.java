package com.aquatriage.module5_flood;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.General_Module.model.User;
import com.aquatriage.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * My Flood Tags & Alerts (student): AquaPoints rewards card, filter chips
 * (All/Pending/Credited) and the Recent FCM Push Alerts log with dispatch latency.
 */
public class FloodMyTagsActivity extends AppCompatActivity {

    private FloodStore store;
    private FloodObservationFilter filter = FloodObservationFilter.ALL;

    private TextView creditedView;
    private TextView pendingView;
    private RecyclerView tagsList;
    private TextView tagsEmptyView;
    private RecyclerView alertsList;
    private TextView alertsEmptyView;
    private Chip allChip;
    private Chip pendingChip;
    private Chip creditedChip;

    enum FloodObservationFilter { ALL, PENDING, CREDITED }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        User user = com.aquatriage.General_Module.CoreApp.auth().getCurrentUser();
        if (user != null && user.isAdmin()) {
            finish(); // student screen; admins never see it
            super.onCreate(savedInstanceState);
            return;
        }
        super.onCreate(savedInstanceState);
        setContentView(R.layout.m5_activity_my_tags);

        store = new FloodStore(this);

        creditedView = findViewById(R.id.m5_tags_credited_value);
        pendingView = findViewById(R.id.m5_tags_pending_value);
        tagsList = findViewById(R.id.m5_tags_list);
        tagsEmptyView = findViewById(R.id.m5_tags_empty);
        alertsList = findViewById(R.id.m5_alerts_list);
        alertsEmptyView = findViewById(R.id.m5_alerts_empty);
        allChip = findViewById(R.id.m5_filter_all);
        pendingChip = findViewById(R.id.m5_filter_pending);
        creditedChip = findViewById(R.id.m5_filter_credited);

        MaterialToolbar toolbar = findViewById(R.id.m5_tags_toolbar);
        // Plain toolbar (not the support action bar): the action-bar up path
        // silently swallows nav-icon clicks when DISPLAY_HOME_AS_UP is off.
        toolbar.setNavigationOnClickListener(v -> finish());
        // Edge-to-edge: keep the toolbar below the status bar so the arrow is tappable.
        View decor = findViewById(android.R.id.content);
        androidx.core.graphics.Insets insets = androidx.core.view.ViewCompat
                .getRootWindowInsets(decor).getInsets(
                        androidx.core.view.WindowInsetsCompat.Type.statusBars());
        decor.setPadding(0, insets.top, 0, 0);

        allChip.setOnClickListener(v -> applyFilter(FloodObservationFilter.ALL));
        pendingChip.setOnClickListener(v -> applyFilter(FloodObservationFilter.PENDING));
        creditedChip.setOnClickListener(v -> applyFilter(FloodObservationFilter.CREDITED));

        render();
        store.startObservationSync(this::render, error -> {
            if (!isFinishing()) {
                android.widget.Toast.makeText(this,
                        R.string.m5_observation_sync_failed,
                        android.widget.Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    protected void onDestroy() {
        if (store != null) store.stopObservationSync();
        super.onDestroy();
    }

    private void applyFilter(FloodObservationFilter newFilter) {
        filter = newFilter;
        allChip.setChecked(filter == FloodObservationFilter.ALL);
        pendingChip.setChecked(filter == FloodObservationFilter.PENDING);
        creditedChip.setChecked(filter == FloodObservationFilter.CREDITED);
        renderTags();
    }

    private void render() {
        int credited = store.getTotalPointsCredited();
        int pending = store.getTotalPointsPending();
        creditedView.setText(getString(R.string.m5_tags_credited, credited));
        pendingView.setText(getString(R.string.m5_tags_pending, pending));
        renderTags();
        renderAlerts();
    }

    private void renderTags() {
        List<FloodObservation> observations = store.getObservations();
        List<FloodObservation> filtered = new ArrayList<>();
        String uid = com.aquatriage.General_Module.auth.FirebaseSession.currentUid();
        for (FloodObservation observation : observations) {
            if (uid == null || !uid.equals(observation.reporterId)) continue; // own tags only
            boolean include = filter == FloodObservationFilter.ALL
                    || (filter == FloodObservationFilter.PENDING && !observation.isConfirmed())
                    || (filter == FloodObservationFilter.CREDITED && observation.isConfirmed());
            if (include) {
                filtered.add(observation);
            }
        }
        // Newest first, matching Recent Observations on the dashboard
        Collections.sort(filtered, (a, b) -> Long.compare(b.createdAt, a.createdAt));
        tagsEmptyView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        if (tagsList.getAdapter() == null) {
            tagsList.setLayoutManager(new LinearLayoutManager(this));
            FloodObservationsAdapter.Listener openDetail = observation -> {
                Intent intent = new Intent(this, FloodZoneDetailActivity.class);
                intent.putExtra(FloodZoneDetailActivity.EXTRA_ZONE_ID, observation.zoneId);
                startActivity(intent);
            };
            tagsList.setAdapter(new FloodObservationsAdapter(true, openDetail,
                    (FloodObservationsAdapter.WithdrawListener) this::confirmWithdraw));
        }
        ((FloodObservationsAdapter) tagsList.getAdapter())
                .submit(filtered, store.getZones());
    }

    private void renderAlerts() {
        List<FloodStore.FloodAlert> alerts = store.getAlerts();
        alertsEmptyView.setVisibility(alerts.isEmpty() ? View.VISIBLE : View.GONE);
        if (alertsList.getAdapter() == null) {
            alertsList.setLayoutManager(new LinearLayoutManager(this));
            alertsList.setAdapter(new FloodAlertsAdapter(alert -> {
                Intent intent = new Intent(this, FloodZoneDetailActivity.class);
                intent.putExtra(FloodZoneDetailActivity.EXTRA_ZONE_ID, alert.zoneId);
                startActivity(intent);
            }));
        }
        ((FloodAlertsAdapter) alertsList.getAdapter()).submit(alerts);
    }

    /** Confirms, then hard-deletes the pending tag (admins lose all access). */
    private void confirmWithdraw(FloodObservation observation) {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.m5_withdraw_title)
                .setMessage(R.string.m5_withdraw_message)
                .setNegativeButton(R.string.m5_withdraw_cancel, null)
                .setPositiveButton(R.string.m5_withdraw_confirm, (dialog, which) -> {
                    if (store.removeObservation(observation.id)) {
                        render();
                        android.widget.Toast.makeText(this,
                                R.string.m5_withdraw_done, android.widget.Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

}
