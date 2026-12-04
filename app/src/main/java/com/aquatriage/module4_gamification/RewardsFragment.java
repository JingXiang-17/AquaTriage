package com.aquatriage.module4_gamification;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;

import java.util.ArrayList;
import java.util.List;

public class RewardsFragment extends Fragment {

    // Fake data for now. Later this will come from Firestore.
    private static final int FAKE_CREDITED_POINTS = 350;
    private static final int FAKE_PENDING_POINTS = 40;

    public RewardsFragment() {
        super(R.layout.m4_fragment_rewards);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Balance card (Lesson 1)
        TextView balanceText = view.findViewById(R.id.m4_rewards_balance);
        TextView pendingText = view.findViewById(R.id.m4_rewards_pending);
        balanceText.setText(getString(R.string.rewards_points_value, FAKE_CREDITED_POINTS));
        pendingText.setText(getResources().getQuantityString(
                R.plurals.rewards_pending_count, FAKE_PENDING_POINTS, FAKE_PENDING_POINTS));

        // Rewards catalog (Lesson 2)
        RecyclerView catalogList = view.findViewById(R.id.m4_rewards_catalog);
        catalogList.setLayoutManager(new LinearLayoutManager(requireContext()));
        catalogList.setAdapter(new RewardAdapter(createFakeCatalog(), this::onRedeemClicked));
    }

    private List<Reward> createFakeCatalog() {
        List<Reward> rewards = new ArrayList<>();
        rewards.add(new Reward("print_20", R.string.rewards_item_printing, 100));
        rewards.add(new Reward("cafe_rm2", R.string.rewards_item_cafe, 200));
        rewards.add(new Reward("merit_claim", R.string.rewards_item_merit, 300));
        return rewards;
    }

    // Temporary: Lesson 3 replaces this with the voucher dialog
    private void onRedeemClicked(Reward reward) {
        String name = getString(reward.getTitleRes());
        Toast.makeText(requireContext(),
                getString(R.string.rewards_redeem_selected, name),
                Toast.LENGTH_SHORT).show();
    }
}