package com.aquatriage.module1_reporting;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aquatriage.R;
import com.aquatriage.module3_tracking.ui.tracking.ReportDetailActivity;
import com.google.android.material.button.MaterialButton;

public class SubmissionSuccessFragment extends Fragment {
    private static final String ARG_REPORT_ID = "report_id";
    private static final String ARG_UPVOTE_OUTCOME = "upvote_outcome";

    public SubmissionSuccessFragment() { super(R.layout.fragment_submission_success); }

    public static SubmissionSuccessFragment create(String reportId) {
        SubmissionSuccessFragment fragment = new SubmissionSuccessFragment();
        Bundle args = new Bundle(); args.putString(ARG_REPORT_ID, reportId); fragment.setArguments(args);
        return fragment;
    }

    /** Success screen for the Me Too path: no new report, just a recorded upvote. */
    public static SubmissionSuccessFragment createUpvoteRecorded(String meTooOutcome) {
        SubmissionSuccessFragment fragment = new SubmissionSuccessFragment();
        Bundle args = new Bundle();
        args.putString(ARG_UPVOTE_OUTCOME, meTooOutcome == null ? "" : meTooOutcome);
        fragment.setArguments(args);
        return fragment;
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        String upvoteOutcome = requireArguments().getString(ARG_UPVOTE_OUTCOME, "");
        TextView reference = view.findViewById(R.id.report_reference);
        MaterialButton viewReport = view.findViewById(R.id.view_report_button);

        if (upvoteOutcome != null && !upvoteOutcome.isEmpty()) {
            // Me-Too mode: explain the outcome, no report reference to open.
            reference.setText(detailFor(upvoteOutcome));
            viewReport.setVisibility(View.GONE);
            TextView pointsNote = view.findViewById(R.id.points_note);
            if ("SUCCESS".equals(upvoteOutcome) || upvoteOutcome.isEmpty()) {
                pointsNote.setVisibility(View.VISIBLE);
                pointsNote.setText("+5 AquaPoints");
            } else {
                pointsNote.setVisibility(View.GONE);
            }
        } else {
            String id = requireArguments().getString(ARG_REPORT_ID, "");
            reference.setText(getString(R.string.report_reference, id));
            viewReport.setOnClickListener(v ->
                    startActivity(ReportDetailActivity.createIntent(requireContext(), id)));
        }
        view.findViewById(R.id.done_button).setOnClickListener(v -> requireActivity().finish());
    }

    private String detailFor(String outcome) {
        switch (outcome) {
            case "ALREADY_VOTED": return getString(R.string.upvote_already_voted);
            case "OWN_REPORT": return getString(R.string.upvote_own_report);
            case "TICKET_CLOSED": return getString(R.string.upvote_closed);
            default: return getString(R.string.upvote_recorded_detail);
        }
    }
}
