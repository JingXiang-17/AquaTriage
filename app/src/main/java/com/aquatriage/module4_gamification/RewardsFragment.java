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
import com.google.firebase.firestore.ListenerRegistration;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RewardsFragment extends Fragment {

    // Single source of truth: balance and pending totals are calculated from this log.
    private final List<PointsTransaction> transactions = new ArrayList<>();
    private final List<PointsTransaction> ledgerTransactions = new ArrayList<>();
    private final List<PointsTransaction> pendingReportTransactions = new ArrayList<>();
    private final List<PointsTransaction> pendingFloodTransactions = new ArrayList<>();
    private final List<PointsTransaction> legacyTransactions = new ArrayList<>();
    private final List<PointsTransaction> legacyStaticTransactions = new ArrayList<>();
    private final List<PointsTransaction> legacyReportTransactions = new ArrayList<>();
    private final List<PointsTransaction> legacyFloodTransactions = new ArrayList<>();
    private final List<Reward> catalog = new ArrayList<>();
    private final List<GamificationScore> leaderboardScores = new ArrayList<>();

    private TitleStore titleStore;
    private FloodWatch floodWatch;

    private TextView balanceText;
    private TextView pendingText;
    private TextView titleText;
    private RewardAdapter rewardAdapter;
    private PointsLogAdapter logAdapter;
    private LeaderboardAdapter leaderboardAdapter;
    private RecyclerView leaderboardList;
    private TextView leaderboardMessage;
    private MaterialButton studentsTab;
    private MaterialButton facultyTab;
    private ListenerRegistration reportRegistration;
    private ListenerRegistration leaderboardRegistration;
    private ListenerRegistration transactionsRegistration;
    private GamificationScore currentAccount;
    private boolean leaderboardLoaded;
    private boolean leaderboardFailed;
    private boolean legacyWelcomeIncluded;
    private boolean accountInitialized;

    public RewardsFragment() {
        super(R.layout.m4_fragment_rewards);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        accountInitialized = false;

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
            catalog.addAll(createRewardCatalog());
            titleStore = new TitleStore(requireContext(), currentUserId());
            legacyStaticTransactions.add(welcomeBonus());
            legacyWelcomeIncluded = true;
            restoreUnlockedTitles();
        }
        refreshFloodTagPoints();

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

        observeTransactions();
        loadMyReports();
        floodWatch = new FloodWatch(requireContext());
        floodWatch.startObservationSync(() -> {
            if (isAdded() && getView() != null) refreshFloodTagPoints();
        }, error -> {
            if (!isAdded() || getView() == null) return;
            android.util.Log.e("RewardsFragment",
                    "Failed to sync flood observations.", error);
            Snackbar.make(requireView(), R.string.rewards_points_sync_error,
                    Snackbar.LENGTH_LONG).show();
        });
    }

    @Override
    public void onDestroyView() {
        if (reportRegistration != null) {
            reportRegistration.remove();
            reportRegistration = null;
        }
        if (leaderboardRegistration != null) {
            leaderboardRegistration.remove();
            leaderboardRegistration = null;
        }
        if (transactionsRegistration != null) {
            transactionsRegistration.remove();
            transactionsRegistration = null;
        }
        if (floodWatch != null) {
            floodWatch.stopObservationSync();
            floodWatch = null;
        }
        balanceText = null;
        pendingText = null;
        titleText = null;
        rewardAdapter = null;
        logAdapter = null;
        leaderboardAdapter = null;
        leaderboardList = null;
        leaderboardMessage = null;
        studentsTab = null;
        facultyTab = null;
        currentAccount = null;
        accountInitialized = false;
        super.onDestroyView();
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
                legacyStaticTransactions.add(spendFor(reward, unlockedAt));
            }
        }
        rebuildLegacyTransactions();
    }

    private void sortNewestFirst() {
        transactions.sort((a, b) -> Long.compare(b.getTimestampMillis(), a.getTimestampMillis()));
    }

    private void rebuildLegacyTransactions() {
        legacyTransactions.clear();
        legacyTransactions.addAll(legacyStaticTransactions);
        legacyTransactions.addAll(legacyReportTransactions);
        legacyTransactions.addAll(legacyFloodTransactions);
    }

    private void rebuildTransactions() {
        transactions.clear();
        transactions.addAll(ledgerTransactions);
        transactions.addAll(pendingReportTransactions);
        transactions.addAll(pendingFloodTransactions);
        sortNewestFirst();
        if (logAdapter != null) {
            logAdapter.notifyDataSetChanged();
        }
    }

    private void observeTransactions() {
        String uid = FirebaseSession.currentUid();
        if (uid == null) return;
        transactionsRegistration = AquaPointsStore.observeTransactions(uid,
                new AquaPointsStore.TransactionsListener() {
                    @Override
                    public void onTransactionsUpdated(
                            @NonNull List<PointsTransaction> updatedTransactions) {
                        if (!isAdded() || getView() == null) return;
                        ledgerTransactions.clear();
                        ledgerTransactions.addAll(updatedTransactions);
                        rebuildTransactions();
                        refreshTotals();
                    }

                    @Override
                    public void onError(@NonNull Exception error) {
                        if (!isAdded() || getView() == null) return;
                        android.util.Log.e("RewardsFragment",
                                "Failed to load the AquaPoints transaction log.", error);
                        Snackbar.make(requireView(), R.string.rewards_points_sync_error,
                                Snackbar.LENGTH_LONG).show();
                    }
                });
    }

    private void initializeAccount() {
        User user = CoreApp.auth() == null ? null : CoreApp.auth().getCurrentUser();
        if (user == null || user.isAdmin()) return;
        List<String> legacyBadges = new ArrayList<>();
        for (Reward reward : catalog) {
            if (reward.isUnlocked()) {
                legacyBadges.add(getString(reward.getTitleRes()));
            }
        }
        AquaPointsStore.initializeAccount(user, legacyTransactions, legacyBadges,
                legacyWelcomeIncluded, error -> {
                    if (error != null) {
                        android.util.Log.e("RewardsFragment",
                                "Failed to initialize the AquaPoints account.", error);
                        if (isAdded() && getView() != null) {
                            Snackbar.make(requireView(), R.string.rewards_points_sync_error,
                                    Snackbar.LENGTH_LONG).show();
                        }
                        return;
                    }
                    if (!isAdded() || getView() == null) return;
                    accountInitialized = true;
                    refreshCurrentAccount();
                });
    }

    // ---------- Points from real reports ----------

    /**
     * Starting points so a new student can try unlocking a title.
     */
    private PointsTransaction welcomeBonus() {
        return new PointsTransaction(
                "welcome_bonus",
                "WELCOME",
                getString(R.string.rewards_log_welcome),
                ReportPoints.WELCOME_BONUS,
                PointsTransaction.Status.CREDITED,
                titleStore.firstVisitAt(System.currentTimeMillis()));
    }

    /**
     * Module 5's flood-tag points, so the app shows one AquaPoints balance.
     */
    private void refreshFloodTagPoints() {
        legacyFloodTransactions.clear();
        pendingFloodTransactions.clear();
        FloodWatch currentFloodWatch = floodWatch == null
                ? new FloodWatch(requireContext()) : floodWatch;
        String uid = FirebaseSession.currentUid();
        for (com.aquatriage.module5_flood.FloodObservation observation
                : currentFloodWatch.observationsForReporter(uid)) {
            String description = getString(R.string.rewards_log_flood_tag,
                    observation.tag.replace('_', ' ').toLowerCase(java.util.Locale.ROOT));
            PointsTransaction transaction = new PointsTransaction(
                    "flood_" + observation.id,
                    "FLOOD_TAG",
                    description,
                    com.aquatriage.module5_flood.FloodObservation.POINTS_PER_TAG,
                    observation.isConfirmed()
                            ? PointsTransaction.Status.CREDITED
                            : PointsTransaction.Status.PENDING,
                    observation.createdAt);
            if (observation.isConfirmed()) {
                legacyFloodTransactions.add(transaction);
            } else {
                pendingFloodTransactions.add(transaction);
            }
        }
        rebuildLegacyTransactions();
        rebuildTransactions();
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
        if (reportRegistration != null) {
            reportRegistration.remove();
        }
        reportRegistration = FirebaseFirestore.getInstance().collection("reports")
                .whereEqualTo("reporterUid", uid)
                .addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE,
                        (snapshot, error) -> {
                    if (error != null) {
                        android.util.Log.e("RewardsFragment",
                                "Failed to refresh the current user's report points.", error);
                        if (isAdded() && getView() != null) {
                            Snackbar.make(requireView(), R.string.rewards_report_sync_error,
                                    Snackbar.LENGTH_LONG).show();
                        }
                        return;
                    }
                    if (snapshot == null || getView() == null) {
                        return;
                    }
                    pendingReportTransactions.clear();
                    legacyReportTransactions.clear();
                    for (DocumentSnapshot report : snapshot.getDocuments()) {
                        PointsTransaction transaction = pointsFor(report);
                        if (transaction.getStatus() == PointsTransaction.Status.CREDITED) {
                            legacyReportTransactions.add(transaction);
                        } else {
                            pendingReportTransactions.add(transaction);
                        }
                    }
                    rebuildLegacyTransactions();
                    rebuildTransactions();
                    if (!snapshot.getMetadata().isFromCache()) {
                        initializeAccount();
                    }
                    refreshTotals();
                });
    }

    private PointsTransaction pointsFor(DocumentSnapshot report) {
        PointsTransaction.Status status = ReportPoints.statusFor(report.getString("status"));
        int label = status == PointsTransaction.Status.CREDITED
                ? R.string.rewards_log_report_validated
                : status == PointsTransaction.Status.REJECTED
                ? R.string.rewards_log_report_rejected
                : R.string.rewards_log_report_submitted;
        Long createdAt = ReportReader.millis(report, "createdAt");
        long time = createdAt == null ? System.currentTimeMillis() : createdAt;
        int amount = status == PointsTransaction.Status.REJECTED
                ? 0 : ReportPoints.POINTS_PER_REPORT;
        return new PointsTransaction(
                "report_" + report.getId(),
                "REPORT_VALIDATED",
                getString(label, placeOf(report)),
                amount,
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
                "title_" + reward.getId(),
                "TITLE_UNLOCK",
                getString(R.string.rewards_log_unlocked, getString(reward.getTitleRes())),
                -reward.getCost(),
                PointsTransaction.Status.CREDITED,
                timeMillis);
    }

    // ---------- Totals ----------
    private int getCreditedBalance() {
        return currentAccount == null
                ? PointsCalculator.creditedBalance(legacyTransactions)
                : currentAccount.getBalance();
    }

    private int getPendingTotal() {
        return PointsCalculator.pendingTotal(pendingTransactions());
    }

    private List<PointsTransaction> pendingTransactions() {
        List<PointsTransaction> pending = new ArrayList<>(pendingReportTransactions);
        pending.addAll(pendingFloodTransactions);
        return pending;
    }

    private void refreshTotals() {
        if (balanceText == null || pendingText == null || titleText == null) return;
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

    private List<Reward> createRewardCatalog() {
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
        User user = CoreApp.auth() == null ? null : CoreApp.auth().getCurrentUser();
        String firebaseUid = FirebaseSession.currentUid();
        if (user == null || user.isAdmin() || reward.isUnlocked()) return;
        if (firebaseUid == null) {
            if (isAdded() && getView() != null) {
                Snackbar.make(requireView(), R.string.rewards_points_sync_error,
                        Snackbar.LENGTH_LONG).show();
            }
            return;
        }
        AquaPointsStore.unlockTitle(firebaseUid, reward.getId(), reward.getCost(),
                getString(reward.getTitleRes()), error -> {
                    if (error != null) {
                        android.util.Log.e("RewardsFragment",
                                "Failed to redeem AquaPoints for a title.", error);
                        if (isAdded() && getView() != null) {
                            String message = error.getMessage();
                            Snackbar.make(requireView(),
                                    message == null || message.trim().isEmpty()
                                            ? getString(R.string.rewards_points_sync_error)
                                            : message,
                                    Snackbar.LENGTH_LONG).show();
                        }
                        return;
                    }
                    if (isAdded() && getView() != null) {
                        showUnlocked(getString(reward.getTitleRes()));
                    }
                });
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
        leaderboardList = view.findViewById(R.id.m4_leaderboard_list);
        leaderboardList.setLayoutManager(new LinearLayoutManager(requireContext()));
        leaderboardAdapter = new LeaderboardAdapter(R.string.rewards_points_value);
        leaderboardList.setAdapter(leaderboardAdapter);
        leaderboardMessage = view.findViewById(R.id.m4_leaderboard_message);

        studentsTab = view.findViewById(R.id.m4_leaderboard_tab_students);
        facultyTab = view.findViewById(R.id.m4_leaderboard_tab_faculty);
        studentsTab.setOnClickListener(v -> showLeaderboard(true));
        facultyTab.setOnClickListener(v -> showLeaderboard(false));

        leaderboardScores.clear();
        leaderboardLoaded = false;
        leaderboardFailed = false;
        showLeaderboard(true); // default: Students
        leaderboardMessage.setText(R.string.rewards_leaderboard_loading);
        leaderboardRegistration = GamificationLeaderboardStore.observeScores(
                new GamificationLeaderboardStore.ScoresListener() {
                    @Override
                    public void onScoresUpdated(
                            @androidx.annotation.NonNull List<GamificationScore> scores) {
                        if (!isAdded() || getView() == null) return;
                        leaderboardScores.clear();
                        leaderboardScores.addAll(scores);
                        leaderboardLoaded = true;
                        leaderboardFailed = false;
                        refreshCurrentAccount();
                        renderLeaderboard();
                    }

                    @Override
                    public void onError(@androidx.annotation.NonNull Exception error) {
                        if (!isAdded() || getView() == null) return;
                        android.util.Log.e("RewardsFragment",
                                "Failed to load the shared gamification leaderboard.", error);
                        leaderboardScores.clear();
                        leaderboardLoaded = true;
                        leaderboardFailed = true;
                        renderLeaderboard();
                    }
                });
    }

    private void showLeaderboard(boolean showStudents) {
        // Selected state drives the toggle colours (m4_toggle_bg / m4_toggle_text)
        studentsTab.setSelected(showStudents);
        facultyTab.setSelected(!showStudents);

        renderLeaderboard();
    }

    private void renderLeaderboard() {
        if (leaderboardAdapter == null || leaderboardList == null
                || leaderboardMessage == null || studentsTab == null) {
            return;
        }
        if (!studentsTab.isSelected()) {
            leaderboardAdapter.setEntries(Collections.emptyList());
            leaderboardList.setVisibility(View.GONE);
            leaderboardMessage.setText(R.string.rewards_leaderboard_faculty_unavailable);
            return;
        }

        leaderboardList.setVisibility(View.VISIBLE);
        if (!leaderboardLoaded) {
            leaderboardAdapter.setEntries(Collections.emptyList());
            leaderboardMessage.setText(R.string.rewards_leaderboard_loading);
        } else if (leaderboardFailed) {
            leaderboardAdapter.setEntries(Collections.emptyList());
            leaderboardMessage.setText(R.string.rewards_leaderboard_error);
        } else if (leaderboardScores.isEmpty()) {
            leaderboardAdapter.setEntries(Collections.emptyList());
            leaderboardMessage.setText(R.string.rewards_leaderboard_empty);
        } else {
            List<LeaderboardEntry> entries =
                    GamificationLeaderboardStore.toLeaderboardEntries(
                            requireContext(), leaderboardScores, FirebaseSession.currentUid());
            leaderboardAdapter.setEntries(
                    LeaderboardPreview.topFiveAndCurrentUser(entries));
            leaderboardMessage.setText("");
        }
    }

    private void refreshCurrentAccount() {
        String currentUid = FirebaseSession.currentUid();
        currentAccount = null;
        if (currentUid != null) {
            for (GamificationScore score : leaderboardScores) {
                if (currentUid.equals(score.getUserId())) {
                    currentAccount = score;
                    break;
                }
            }
        }
        if (currentAccount != null && accountInitialized) {
            for (Reward reward : catalog) {
                reward.setUnlocked(currentAccount.getBadges().contains(
                        getString(reward.getTitleRes())));
            }
        }
        refreshTotals();
    }

}