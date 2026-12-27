package com.aquatriage.General_Module.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.aquatriage.General_Module.CoreApp;
import com.aquatriage.R;
import com.aquatriage.General_Module.model.User;
import com.aquatriage.General_Module.shell.Navigator;
import com.aquatriage.module1_reporting.ReportingActivity;
import com.aquatriage.module3_tracking.data.repository.CaseTrackingRepository;
import com.aquatriage.module3_tracking.model.DefectReport;
import com.aquatriage.module3_tracking.model.TicketStatus;
import com.aquatriage.module3_tracking.ui.tracking.ReportDetailActivity;
import com.aquatriage.module5_flood.FloodDashboardActivity;
import com.aquatriage.module5_flood.FloodRiskCalculator;
import com.aquatriage.module5_flood.FloodWatch;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;

/**
 * Home screen (NAVIGATION.md §3): the reporting CTA is the hero action; flood
 * status is a compact add-on card; recent reports start collapsed and expand
 * on tap. The list shows the 3 most recent of the user's reports (module 3).
 */
public class HomeFragment extends Fragment {

    private static final int RECENT_REPORTS_SHOWN = 3;

    private ListenerRegistration reportsListener;
    private LinearLayout recentContainer;
    private View recentSeeAll;

    public HomeFragment() {
        super(R.layout.gm_fragment_home);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        User user = CoreApp.auth().getCurrentUser();
        if (user == null) {
            return;
        }

        ((TextView) view.findViewById(R.id.tv_greeting))
                .setText(getString(R.string.gm_hello_user, user.getFullName())
                        + "  •  " + (user.isAdmin() ? "Admin" : "Student"));

        bindSaveHeadline(view);

        // Hero CTA → module 1 reporting flow
        view.findViewById(R.id.btn_report_leak).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ReportingActivity.class)));

        bindFloodWatchCard(view);

        // Recent reports: header tap toggles the section, "See all" opens the tab
        recentContainer = view.findViewById(R.id.container_recent_reports);
        View recentHeader = view.findViewById(R.id.row_recent_header);
        recentHeader.setOnClickListener(v -> {
            boolean expanded = recentContainer.getVisibility() == View.VISIBLE;
            recentContainer.setVisibility(expanded ? View.GONE : View.VISIBLE);
            ImageView chevron = view.findViewById(R.id.iv_recent_chevron);
            chevron.setRotation(expanded ? 0f : 90f);
            if (!expanded && recentContainer.getChildCount() == 0) {
                startObservingReports();
            }
        });
        recentSeeAll = view.findViewById(R.id.tv_recent_see_all);
        recentSeeAll.setOnClickListener(v ->
                ((Navigator) requireActivity()).navigateTo(CoreApp.MY_REPORTS_ID));
        // Hide "See all" for admins: they triage from the Queue tab instead.
        if (user.isAdmin()) {
            recentSeeAll.setVisibility(View.GONE);
        }
    }

    private void bindFloodWatchCard(View view) {
        TextView badge = view.findViewById(R.id.tv_flood_risk_badge);
        TextView zones = view.findViewById(R.id.tv_flood_zones);
        View card = view.findViewById(R.id.card_flood_watch);

        FloodRiskCalculator.RiskLevel highest;
        int zoneCount;
        try {
            FloodWatch watch = new FloodWatch(requireContext());
            highest = watch.highestRisk();
            zoneCount = watch.zones().size();
        } catch (IllegalStateException e) {
            // Unreadable local prototype data must not break the Home screen.
            highest = FloodRiskCalculator.RiskLevel.LOW;
            zoneCount = 0;
        }

        int fill;
        int textColor;
        int label;
        switch (highest) {
            case CRITICAL:
                fill = R.color.aqua_error;
                textColor = R.color.white;
                label = R.string.m5_risk_critical;
                break;
            case ELEVATED:
                fill = R.color.aqua_amber_tint;
                textColor = R.color.aqua_amber_ink;
                label = R.string.m5_risk_elevated;
                break;
            default:
                fill = R.color.aqua_blue_tint;
                textColor = R.color.aqua_navy;
                label = R.string.m5_risk_low;
                break;
        }
        badge.setText(label);
        badge.getBackground().setTint(ContextCompat.getColor(requireContext(), fill));
        badge.setTextColor(ContextCompat.getColor(requireContext(), textColor));

        zones.setText(getString(R.string.gm_home_flood_zones_fmt, zoneCount));

        card.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), FloodDashboardActivity.class)));
        // The mockup's "View campus flood map & radar" link row
        View link = view.findViewById(R.id.tv_flood_link);
        if (link != null) {
            link.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), FloodDashboardActivity.class)));
        }
    }

    private final PendingAuthListener pendingAuthListener = new PendingAuthListener();

    private void startObservingReports() {
        if (reportsListener != null) {
            return;
        }
        CaseTrackingRepository repository = CaseTrackingRepository.getInstance(requireContext());
        String uid = repository.getCurrentUserUid();
        if (TextUtils.isEmpty(uid)) {
            // Anonymous Firebase sign-in may still be in flight — populate once ready.
            FirebaseAuth.getInstance().addAuthStateListener(pendingAuthListener);
            return;
        }
        reportsListener = repository.observeUserReports(uid,
                new CaseTrackingRepository.ReportsListener() {
                    @Override
                    public void onReportsUpdated(@NonNull List<DefectReport> reports) {
                        if (getView() == null) {
                            return;
                        }
                        renderRecentReports(reports);
                    }

                    @Override
                    public void onError(@NonNull Exception error) {
                        if (getView() != null) {
                            showEmptyRecent();
                        }
                    }
                });
    }

    /** Waits for the in-flight anonymous sign-in, then starts the reports query. */
    private class PendingAuthListener implements FirebaseAuth.AuthStateListener {
        @Override
        public void onAuthStateChanged(@NonNull FirebaseAuth firebaseAuth) {
            if (firebaseAuth.getCurrentUser() != null && getView() != null) {
                firebaseAuth.removeAuthStateListener(this);
                startObservingReports();
            }
        }
    }

    private void renderRecentReports(List<DefectReport> reports) {
        recentContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        if (reports == null || reports.isEmpty()) {
            showEmptyRecent();
            return;
        }
        int shown = Math.min(reports.size(), RECENT_REPORTS_SHOWN);
        for (int i = 0; i < shown; i++) {
            DefectReport report = reports.get(i);
            View row = inflater.inflate(R.layout.gm_item_recent_report, recentContainer, false);
            bindRecentRow(row, report);
            recentContainer.addView(row);
        }
    }

    private void bindRecentRow(View row, DefectReport report) {
        TextView title = row.findViewById(R.id.tv_recent_title);
        String location = report.getDisplayLocation();
        title.setText(TextUtils.isEmpty(location)
                ? report.getFaultCategory() : location);

        TextView status = row.findViewById(R.id.tv_recent_status);
        TicketStatus ticketStatus = TicketStatus.fromValue(report.getStatus());
        status.setText(ticketStatus.getDisplayLabel());

        TextView time = row.findViewById(R.id.tv_recent_time);
        long timestamp = report.getUpdatedAt() > 0
                ? report.getUpdatedAt() : report.getCreatedAt();
        time.setText(timestamp > 0
                ? DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(timestamp))
                : "");

        row.setOnClickListener(v -> {
            String reportId = report.getReportId();
            if (!TextUtils.isEmpty(reportId)) {
                startActivity(ReportDetailActivity.createIntent(requireContext(), reportId));
            }
        });
    }

    private void showEmptyRecent() {
        recentContainer.removeAllViews();
        TextView empty = new TextView(requireContext());
        empty.setText(R.string.gm_home_recent_reports_empty);
        empty.setTextColor(ContextCompat.getColor(requireContext(), R.color.aqua_slate));
        empty.setTextSize(12);
        empty.setPadding(0, getResources().getDimensionPixelSize(R.dimen.space_8), 0, 0);
        recentContainer.addView(empty);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        FirebaseAuth.getInstance().removeAuthStateListener(pendingAuthListener);
        if (reportsListener != null) {
            reportsListener.remove();
            reportsListener = null;
        }
    }

    /**
     * Hero line "Save the Campus." as one autosizing TextView with colored
     * spans — identical size for every word, never wrapping ("Campus" stayed
     * intact) and never shrinking one word more than another.
     */
    private void bindSaveHeadline(@NonNull View view) {
        TextView headline = view.findViewById(R.id.tv_headline_save);
        if (headline == null) return;
        int navy = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.gm_primary);
        int blue = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.gm_focus);
        android.text.SpannableString text = new android.text.SpannableString("Save the Campus.");
        text.setSpan(new android.text.style.ForegroundColorSpan(navy), 0, 8,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new android.text.style.ForegroundColorSpan(blue), 8, 16,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        headline.setText(text);
    }
}
