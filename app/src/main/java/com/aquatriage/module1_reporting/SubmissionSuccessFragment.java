package com.aquatriage.module1_reporting;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aquatriage.R;
import com.google.android.material.button.MaterialButton;

public class SubmissionSuccessFragment extends Fragment {
    public SubmissionSuccessFragment() { super(R.layout.fragment_submission_success); }
    public static SubmissionSuccessFragment create(String reportId) {
        SubmissionSuccessFragment fragment = new SubmissionSuccessFragment();
        Bundle args = new Bundle(); args.putString("report_id", reportId); fragment.setArguments(args);
        return fragment;
    }
    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        String id = requireArguments().getString("report_id", "");
        ((TextView) view.findViewById(R.id.report_reference)).setText(getString(R.string.report_reference, id));
        view.<MaterialButton>findViewById(R.id.view_report_button).setOnClickListener(v -> {
            android.widget.Toast.makeText(requireContext(), R.string.module3_tracking_hook, android.widget.Toast.LENGTH_LONG).show();
        });
        view.<MaterialButton>findViewById(R.id.done_button).setOnClickListener(v -> requireActivity().finish());
    }
}
