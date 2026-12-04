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

    // Fake data for now. Later this will come from Firestore.
    private static final int FAKE_STARTING_POINTS = 350;
    private static final int FAKE_PENDING_POINTS = 40;

    private int creditedPoints = FAKE_STARTING_POINTS; // changes when the user redeems
    private TextView balanceText;
    private RewardAdapter rewardAdapter;

    public RewardsFragment() {
        super(R.layout.m4_fragment_rewards);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Balance card
        balanceText = view.findViewById(R.id.m4_rewards_balance);
        TextView pendingText = view.findViewById(R.id.m4_rewards_pending);
        pendingText.setText(getResources().getQuantityString(
                R.plurals.rewards_pending_count, FAKE_PENDING_POINTS, FAKE_PENDING_POINTS));
        updateBalanceText();

        // Rewards catalog
        RecyclerView catalogList = view.findViewById(R.id.m4_rewards_catalog);
        catalogList.setLayoutManager(new LinearLayoutManager(requireContext()));
        rewardAdapter = new RewardAdapter(createFakeCatalog(), creditedPoints, this::confirmRedeem);
        catalogList.setAdapter(rewardAdapter);
    }

    private void updateBalanceText() {
        balanceText.setText(getString(R.string.rewards_points_value, creditedPoints));
    }

    private List<Reward> createFakeCatalog() {
        List<Reward> rewards = new ArrayList<>();
        rewards.add(new Reward("print_20", R.string.rewards_item_printing, 100));
        rewards.add(new Reward("cafe_rm2", R.string.rewards_item_cafe, 200));
        rewards.add(new Reward("merit_claim", R.string.rewards_item_merit, 300));
        return rewards;
    }

    // Step 1: ask first, because points can't be given back
    private void confirmRedeem(Reward reward) {
        String name = getString(reward.getTitleRes());
        int balanceAfter = creditedPoints - reward.getCost();

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.rewards_confirm_title)
                .setMessage(getString(R.string.rewards_confirm_message,
                        name, reward.getCost(), balanceAfter))
                .setNegativeButton(R.string.rewards_confirm_cancel, null) // null = just close
                .setPositiveButton(R.string.rewards_confirm_yes, (dialog, which) -> redeem(reward))
                .show();
    }

    // Step 2: deduct the points and refresh the screen
    private void redeem(Reward reward) {
        if (reward.getCost() > creditedPoints) {
            return; // safety check: never allow a negative balance
        }
        creditedPoints -= reward.getCost();
        updateBalanceText();
        rewardAdapter.setBalance(creditedPoints);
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
                .setView(dialogView)          // use our custom layout inside the dialog
                .setCancelable(false)         // must tap Done, so the code isn't lost by accident
                .setPositiveButton(R.string.rewards_voucher_done, null)
                .show();
    }
}