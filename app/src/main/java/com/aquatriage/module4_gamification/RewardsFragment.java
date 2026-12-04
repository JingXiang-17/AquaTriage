package com.aquatriage.module4_gamification;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aquatriage.R;

public class RewardsFragment extends Fragment {

    // Fake data for now. Later this will come from Firestore.
    private static final int FAKE_CREDITED_POINTS = 350;
    private static final int FAKE_PENDING_POINTS = 40;

    public RewardsFragment() {
        super(R.layout.m4_fragment_rewards); // which XML this screen uses
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Connect Java to the XML elements by their IDs
        TextView balanceText = view.findViewById(R.id.m4_rewards_balance);
        TextView pendingText = view.findViewById(R.id.m4_rewards_pending);

        // Fill in the numbers
        balanceText.setText(getString(R.string.rewards_points_value, FAKE_CREDITED_POINTS));
        pendingText.setText(getResources().getQuantityString(
                R.plurals.rewards_pending_count, FAKE_PENDING_POINTS, FAKE_PENDING_POINTS));
    }
}