package com.aquatriage.module4_gamification;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class RewardsFragment extends Fragment {

    private static final long HOUR_MILLIS = 60L * 60 * 1000;
    private static final long DAY_MILLIS = 24 * HOUR_MILLIS;

    // The points log is the single source of truth.
    // Balance and pending totals are CALCULATED from it, never stored separately.
    private final List<PointsTransaction> transactions = new ArrayList<>();

    private TextView balanceText;
    private TextView pendingText;
    private RewardAdapter rewardAdapter;
    private PointsLogAdapter logAdapter;

    public RewardsFragment() {
        super(R.layout.m4_fragment_rewards);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (transactions.isEmpty()) {
            transactions.addAll(createFakeLog()); // fake data until Firestore is connected
        }

        balanceText = view.findViewById(R.id.m4_rewards_balance);
        pendingText = view.findViewById(R.id.m4_rewards_pending);

        // Rewards catalog
        RecyclerView catalogList = view.findViewById(R.id.m4_rewards_catalog);
        catalogList.setLayoutManager(new LinearLayoutManager(requireContext()));
        rewardAdapter = new RewardAdapter(createFakeCatalog(), getCreditedBalance(), this::confirmRedeem);
        catalogList.setAdapter(rewardAdapter);

        // Points log
        RecyclerView logList = view.findViewById(R.id.m4_rewards_points_log);
        logList.setLayoutManager(new LinearLayoutManager(requireContext()));
        logAdapter = new PointsLogAdapter(transactions);
        logList.setAdapter(logAdapter);

        refreshTotals();
    }

    // ---------- Totals (calculated from the log) ----------

    private int getCreditedBalance() {
        int total = 0;
        for (PointsTransaction t : transactions) {
            if (t.getStatus() == PointsTransaction.Status.CREDITED) {
                total += t.getAmount(); // negative amounts (redemptions) subtract
            }
        }
        return total;
    }

    private int getPendingTotal() {
        int total = 0;
        for (PointsTransaction t : transactions) {
            if (t.getStatus() == PointsTransaction.Status.PENDING) {
                total += t.getAmount();
            }
        }
        return total;
    }

    private void refreshTotals() {
        int balance = getCreditedBalance();
        int pending = getPendingTotal();
        balanceText.setText(getString(R.string.rewards_points_value, balance));
        pendingText.setText(getResources().getQuantityString(
                R.plurals.rewards_pending_count, pending, pending));
        rewardAdapter.setBalance(balance);
    }

    // ---------- Fake data ----------

    private List<Reward> createFakeCatalog() {
        List<Reward> rewards = new ArrayList<>();
        rewards.add(new Reward("print_20", R.string.rewards_item_printing, 100));
        rewards.add(new Reward("cafe_rm2", R.string.rewards_item_cafe, 200));
        rewards.add(new Reward("merit_claim", R.string.rewards_item_merit, 300));
        return rewards;
    }

    /** Newest first. Credited entries add up to 350; pending entries add up to 40. */
    private List<PointsTransaction> createFakeLog() {
        long now = System.currentTimeMillis();
        List<PointsTransaction> log = new ArrayList<>();
        log.add(new PointsTransaction(
                getString(R.string.rewards_log_report_submitted, "FSKTM Bilik Kuliah 2"),
                20, PointsTransaction.Status.PENDING, now - 2 * HOUR_MILLIS));
        log.add(new PointsTransaction(
                getString(R.string.rewards_log_flood_tag, "Water pooling"),
                20, PointsTransaction.Status.PENDING, now - DAY_MILLIS));
        log.add(new PointsTransaction(
                getString(R.string.rewards_log_report_validated, "KK12 washroom"),
                150, PointsTransaction.Status.CREDITED, now - 3 * DAY_MILLIS));
        log.add(new PointsTransaction(
                getString(R.string.rewards_log_report_validated, "KK10 water dispenser"),
                100, PointsTransaction.Status.CREDITED, now - 5 * DAY_MILLIS));
        log.add(new PointsTransaction(
                getString(R.string.rewards_log_flood_tag, "Drain overflow"),
                50, PointsTransaction.Status.CREDITED, now - 7 * DAY_MILLIS));
        log.add(new PointsTransaction(
                getString(R.string.rewards_log_report_validated, "FSKTM pantry sink"),
                50, PointsTransaction.Status.CREDITED, now - 9 * DAY_MILLIS));
        return log;
    }

    // ---------- Redeem flow ----------

    // Step 1: ask first, because points can't be given back
    private void confirmRedeem(Reward reward) {
        String name = getString(reward.getTitleRes());
        int balanceAfter = getCreditedBalance() - reward.getCost();

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.rewards_confirm_title)
                .setMessage(getString(R.string.rewards_confirm_message,
                        name, reward.getCost(), balanceAfter))
                .setNegativeButton(R.string.rewards_confirm_cancel, null)
                .setPositiveButton(R.string.rewards_confirm_yes, (dialog, which) -> redeem(reward))
                .show();
    }

    // Step 2: record a negative transaction; the balance updates itself
    private void redeem(Reward reward) {
        if (reward.getCost() > getCreditedBalance()) {
            return; // safety check: never allow a negative balance
        }
        String name = getString(reward.getTitleRes());
        PointsTransaction redemption = new PointsTransaction(
                getString(R.string.rewards_log_redeemed, name),
                -reward.getCost(),
                PointsTransaction.Status.CREDITED,
                System.currentTimeMillis());

        transactions.add(0, redemption);      // add at the top (newest first)
        logAdapter.notifyItemInserted(0);     // tell the list: one new row at position 0
        refreshTotals();
        showVoucher(reward);
    }

    // Step 3: show the single-use voucher code
    private void showVoucher(Reward reward) {
        View dialogView = getLayoutInflater().inflate(R.layout.m4_dialog_voucher, null);
        TextView codeText = dialogView.findViewById(R.id.m4_voucher_code);
        TextView rewardText = dialogView.findViewById(R.id.m4_voucher_reward);
        TextView issuedText = dialogView.findViewById(R.id.m4_voucher_issued);

        codeText.setText(VoucherCodeGenerator.newCode());
        rewardText.setText(reward.getTitleRes());
        String now = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(new Date());
        issuedText.setText(getString(R.string.rewards_voucher_issued, now));

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.rewards_voucher_title)
                .setView(dialogView)
                .setCancelable(false)
                .setPositiveButton(R.string.rewards_voucher_done, null)
                .show();
    }
}