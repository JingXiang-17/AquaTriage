package com.aquatriage.module4_gamification;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.General_Module.CoreApp;
import com.aquatriage.General_Module.auth.FirebaseSession;
import com.aquatriage.General_Module.model.User;
import com.aquatriage.R;
import com.aquatriage.module5_flood.FloodWatch;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class RewardsFragment extends Fragment {

    // Single source of truth: balance and pending totals are calculated from this log.
    private final List<PointsTransaction> transactions = new ArrayList<>();
    private final List<Reward> catalog = new ArrayList<>();

    private TitleStore titleStore;

    private TextView balanceText;
    private TextView pendingText;
    private TextView titleText;
    private RewardAdapter rewardAdapter;
    private PointsLogAdapter logAdapter;
    private LeaderboardAdapter leaderboardAdapter;
    private MaterialButton studentsTab;
    private MaterialButton facultyTab;

    public RewardsFragment() {
        super(R.layout.m4_fragment_rewards);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Defensive: admins have no rewards — only students and staff earn points.
        com.aquatriage.General_Module.model.User rewardsUser =
                com.aquatriage.General_Module.CoreApp.auth().getCurrentUser();
        if (rewardsUser != null && rewardsUser.isAdmin()) {
            // Hide every content view: admins never earn or spend AquaPoints.
            for (int i = 0; i < ((android.view.ViewGroup) view).getChildCount(); i++) {
                ((android.view.ViewGroup) view).getChildAt(i).setVisibility(View.GONE);
            }
            return;
        }

        boolean firstLoad = catalog.isEmpty();
        if (firstLoad) {
            catalog.addAll(createFakeCatalog());
            titleStore = new TitleStore(requireContext(), currentUserId());
            transactions.add(welcomeBonus());
            addFloodTagPoints();
            restoreUnlockedTitles();
        }

        balanceText = view.findViewById(R.id.m4_rewards_balance);
        pendingText = view.findViewById(R.id.m4_rewards_pending);
        titleText = view.findViewById(R.id.m4_rewards_title);

        // Rewards catalog
        RecyclerView catalogList = view.findViewById(R.id.m4_rewards_catalog);
        catalogList.setLayoutManager(new LinearLayoutManager(requireContext()));
        rewardAdapter = new RewardAdapter(catalog, getCreditedBalance(), this::confirmUnlock);
        catalogList.setAdapter(rewardAdapter);

        // Points log
        RecyclerView logList = view.findViewById(R.id.m4_rewards_points_log);
        logList.setLayoutManager(new LinearLayoutManager(requireContext()));
        logAdapter = new PointsLogAdapter(transactions);
        logList.setAdapter(logAdapter);

        refreshTotals();
        setUpLeaderboard(view);

        if (firstLoad) {
            loadMyReports();
        }
    }

    // ---------- Saved titles ----------

    private String currentUserId() {
        User user = CoreApp.auth() == null ? null : CoreApp.auth().getCurrentUser();
        return user == null ? "guest" : user.getId();
    }

    /**
     * Marks saved titles as unlocked and puts their spend back into the points log.
     */
    private void restoreUnlockedTitles() {
        for (Reward reward : catalog) {
            long unlockedAt = titleStore.unlockedAt(reward.getId());
            if (unlockedAt > 0) {
                reward.setUnlocked(true);
                transactions.add(spendFor(reward, unlockedAt));
            }
        }
        sortNewestFirst();
    }

    private void sortNewestFirst() {
        transactions.sort((a, b) -> Long.compare(b.getTimestampMillis(), a.getTimestampMillis()));
    }

    // ---------- Points from real reports ----------

    /**
     * Starting points so a new student can try unlocking a title.
     */
    private PointsTransaction welcomeBonus() {
        return new PointsTransaction(
                getString(R.string.rewards_log_welcome),
                ReportPoints.WELCOME_BONUS,
                PointsTransaction.Status.CREDITED,
                titleStore.firstVisitAt(System.currentTimeMillis()));
    }

    /**
     * Module 5's flood-tag points, so the app shows one AquaPoints balance.
     */
    private void addFloodTagPoints() {
        FloodWatch floodWatch = new FloodWatch(requireContext());
        long now = System.currentTimeMillis();
        int credited = floodWatch.creditedTagPoints();
        int pending = floodWatch.pendingTagPoints();
        if (credited > 0) {
            transactions.add(new PointsTransaction(getString(R.string.rewards_log_flood_tags),
                    credited, PointsTransaction.Status.CREDITED, now));
        }
        if (pending > 0) {
            transactions.add(new PointsTransaction(getString(R.string.rewards_log_flood_tags),
                    pending, PointsTransaction.Status.PENDING, now));
        }
    }

    /**
     * Adds one points entry per report this user submitted (Module 1's "reports" collection).
     */
    @SuppressLint("NotifyDataSetChanged")
    private void loadMyReports() {
        String uid = FirebaseSession.currentUid();
        if (uid == null) {
            return; // no Firebase session yet; only local entries show
        }
        FirebaseFirestore.getInstance().collection("reports")
                .whereEqualTo("reporterUid", uid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (getView() == null) {
                        return; // screen closed while loading
                    }
                    for (DocumentSnapshot report : snapshot.getDocuments()) {
                        transactions.add(pointsFor(report));
                    }
                    sortNewestFirst();
                    logAdapter.notifyDataSetChanged();
                    refreshTotals();
                    showLeaderboard(studentsTab.isSelected()); // your points changed
                });
    }

    private PointsTransaction pointsFor(DocumentSnapshot report) {
        PointsTransaction.Status status = ReportPoints.statusFor(report.getString("status"));
        int label = status == PointsTransaction.Status.CREDITED
                ? R.string.rewards_log_report_validated
                : R.string.rewards_log_report_submitted;
        Long createdAt = ReportReader.millis(report, "createdAt");
        long time = createdAt == null ? System.currentTimeMillis() : createdAt;
        return new PointsTransaction(
                getString(label, placeOf(report)),
                ReportPoints.POINTS_PER_REPORT,
                status,
                time);
    }

    /**
     * "Building · Room", falling back to the fault category.
     */
    private String placeOf(DocumentSnapshot report) {
        String building = report.getString("building");
        String room = report.getString("room");
        boolean hasBuilding = building != null && !building.trim().isEmpty();
        boolean hasRoom = room != null && !room.trim().isEmpty();
        if (hasBuilding && hasRoom) {
            return building.trim() + " · " + room.trim();
        } else if (hasBuilding) {
            return building.trim();
        } else if (hasRoom) {
            return room.trim();
        }
        String category = report.getString("category");
        return category == null || category.trim().isEmpty() ? getString(R.string.rewards_log_water_fault) : category.trim();
    }

    private PointsTransaction spendFor(Reward reward, long timeMillis) {
        return new PointsTransaction(
                getString(R.string.rewards_log_unlocked, getString(reward.getTitleRes())),
                -reward.getCost(),
                PointsTransaction.Status.CREDITED,
                timeMillis);
    }

    // ---------- Totals ----------
    private int getCreditedBalance() {
        return PointsCalculator.creditedBalance(transactions);
    }

    private int getPendingTotal() {
        return PointsCalculator.pendingTotal(transactions);
    }

    private void refreshTotals() {
        int balance = getCreditedBalance();
        int pending = getPendingTotal();
        balanceText.setText(getString(R.string.rewards_points_value, balance));
        pendingText.setText(getResources().getQuantityString(
                R.plurals.rewards_pending_count, pending, pending));
        rewardAdapter.setBalance(balance);

        Reward title = TitleCalculator.currentTitle(catalog);
        if (title == null) {
            titleText.setText(R.string.rewards_no_title);
        } else {
            titleText.setText(getString(R.string.rewards_current_title, getString(title.getTitleRes())));
        }
    }

    // ---------- Title catalog ----------

    private List<Reward> createFakeCatalog() {
        List<Reward> rewards = new ArrayList<>();
        rewards.add(new Reward("water_watcher", R.string.rewards_title_water_watcher, 100));
        rewards.add(new Reward("leak_hunter", R.string.rewards_title_leak_hunter, 200));
        rewards.add(new Reward("campus_guardian", R.string.rewards_title_campus_guardian, 300));
        return rewards;
    }

    // ---------- Unlock flow ----------

    /**
     * Asks for confirmation, since spent points cannot be refunded.
     */
    private void confirmUnlock(Reward reward) {
        String name = getString(reward.getTitleRes());
        int balanceAfter = getCreditedBalance() - reward.getCost();

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.rewards_confirm_title)
                .setMessage(getString(R.string.rewards_confirm_message,
                        name, reward.getCost(), balanceAfter))
                .setNegativeButton(R.string.rewards_confirm_cancel, null)
                .setPositiveButton(R.string.rewards_confirm_yes, (dialog, which) -> unlock(reward))
                .show();
    }

    /**
     * Records the unlock as a negative transaction and refreshes the totals.
     */
    private void unlock(Reward reward) {
        if (reward.isUnlocked() || reward.getCost() > getCreditedBalance()) {
            return; // never unlock twice or allow a negative balance
        }
        long now = System.currentTimeMillis();
        reward.setUnlocked(true);
        titleStore.markUnlocked(reward.getId(), now);

        transactions.add(0, spendFor(reward, now)); // newest first
        logAdapter.notifyItemInserted(0);
        refreshTotals(); // also redraws the catalog, so the row shows "Unlocked ✓"
        showLeaderboard(studentsTab.isSelected()); // your row now shows the new title
        showUnlocked(getString(reward.getTitleRes()));
    }

    private void showUnlocked(String name) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.rewards_unlocked_dialog_title)
                .setMessage(getString(R.string.rewards_unlocked_dialog_message, name))
                .setPositiveButton(R.string.rewards_unlocked_dialog_done, null)
                .show();
    }

    // ---------- Leaderboard ----------

    private void setUpLeaderboard(View view) {
        RecyclerView list = view.findViewById(R.id.m4_leaderboard_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        leaderboardAdapter = new LeaderboardAdapter(R.string.rewards_points_value);
        list.setAdapter(leaderboardAdapter);

        studentsTab = view.findViewById(R.id.m4_leaderboard_tab_students);
        facultyTab = view.findViewById(R.id.m4_leaderboard_tab_faculty);
        studentsTab.setOnClickListener(v -> showLeaderboard(true));
        facultyTab.setOnClickListener(v -> showLeaderboard(false));

        showLeaderboard(true); // default: Students
    }

    private void showLeaderboard(boolean showStudents) {
        // Selected state drives the toggle colours (m4_toggle_bg / m4_toggle_text)
        studentsTab.setSelected(showStudents);
        facultyTab.setSelected(!showStudents);

        List<LeaderboardEntry> entries = showStudents
                ? createFakeStudentRanking()
                : createFakeFacultyRanking();

        // Highest points first
        entries.sort((a, b) -> Integer.compare(b.getPoints(), a.getPoints()));
        leaderboardAdapter.setEntries(entries);
    }

    /**
     * Unsorted fake data; showLeaderboard() sorts it.
     */
    private List<LeaderboardEntry> createFakeStudentRanking() {
        List<LeaderboardEntry> list = new ArrayList<>();
        list.add(new LeaderboardEntry("Priya Devi", "KK10", 290, false));
        list.add(new LeaderboardEntry("Aina Sofea", "FSKTM", 820, false));
        list.add(new LeaderboardEntry(myName(), mySubtitle(), PointsCalculator.earnedTotal(transactions), true));
        list.add(new LeaderboardEntry("Lim Wei Jie", "KK12", 640, false));
        list.add(new LeaderboardEntry("Chong Kai Xin", "FSKTM", 180, false));
        list.add(new LeaderboardEntry("Muhammad Haziq", "Faculty of Engineering", 510, false));
        return list;
    }

    /**
     * "Tasha Tan (You)", or just "You" if no one is logged in.
     */
    private String myName() {
        User user = CoreApp.auth() == null ? null : CoreApp.auth().getCurrentUser();
        if (user == null || user.getFullName() == null || user.getFullName().trim().isEmpty()) {
            return getString(R.string.rewards_leaderboard_you);
        }
        return getString(R.string.rewards_leaderboard_you_named, user.getFullName().trim());
    }

    /**
     * "@username", plus the current title, e.g. "@tasha · Leak Hunter".
     */
    private String mySubtitle() {
        User user = CoreApp.auth() == null ? null : CoreApp.auth().getCurrentUser();
        String handle = user == null ? "" : "@" + user.getUsername();
        Reward title = TitleCalculator.currentTitle(catalog);
        if (title == null) {
            return handle;
        }
        if (handle.isEmpty()) {
            return getString(title.getTitleRes());
        }
        return getString(R.string.rewards_leaderboard_with_title, handle, getString(title.getTitleRes()));
    }

    private List<LeaderboardEntry> createFakeFacultyRanking() {
        List<LeaderboardEntry> list = new ArrayList<>();
        list.add(facultyEntry("KK10", 1210, 22, false));
        list.add(facultyEntry("FSKTM", 2140, 38, true)); // current user's faculty
        list.add(facultyEntry("Faculty of Science", 860, 17, false));
        list.add(facultyEntry("KK12", 1980, 41, false));
        list.add(facultyEntry("Faculty of Engineering", 1560, 29, false));
        return list;
    }

    private LeaderboardEntry facultyEntry(String name, int points, int contributors, boolean isMine) {
        String subtitle = getResources().getQuantityString(
                R.plurals.rewards_leaderboard_contributors, contributors, contributors);
        return new LeaderboardEntry(name, subtitle, points, isMine);
    }
}