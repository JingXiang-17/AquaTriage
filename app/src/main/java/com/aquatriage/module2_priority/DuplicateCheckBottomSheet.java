package com.aquatriage.module2_priority;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.aquatriage.R;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;

/**
 * "A report already exists for this location" sheet (NAVIGATION.md §4 step 4,
 * DESIGN.md §14.5).
 *
 * <p>The host listens with {@code getSupportFragmentManager().setFragmentResultListener(
 * RESULT_KEY, ...)}. The result bundle holds {@link #RESULT_ACTION}, the ticket and location
 * IDs, and for Me Too the {@link MeTooResult.Outcome} name in {@link #RESULT_OUTCOME}.</p>
 *
 * <p>Module 1 integration: after AI triage returns a locationId, call
 * {@link DuplicateChecker#findOpenTicket}; if a ticket comes back, show this sheet,
 * otherwise go straight to VerificationFormActivity.</p>
 */
public final class DuplicateCheckBottomSheet extends BottomSheetDialogFragment {
    public static final String TAG = "m2_duplicate_check";
    public static final String RESULT_KEY = "m2_duplicate_check_result";
    public static final String RESULT_ACTION = "action";
    public static final String RESULT_TICKET_ID = "ticketId";
    public static final String RESULT_LOCATION_ID = "locationId";
    public static final String RESULT_OUTCOME = "outcome";
    public static final String ACTION_ME_TOO = "me_too";
    public static final String ACTION_DIFFERENT_ISSUE = "different_issue";

    private static final String ARG_TICKET_ID = "ticketId";
    private static final String ARG_USER_ID = "userId";

    private final TicketRepository repository = TicketRepositoryProvider.get();
    private MaterialButton meTooButton;
    private MaterialButton differentButton;

    public static DuplicateCheckBottomSheet newInstance(String ticketId, String userId) {
        Bundle args = new Bundle();
        args.putString(ARG_TICKET_ID, ticketId);
        args.putString(ARG_USER_ID, userId);
        DuplicateCheckBottomSheet sheet = new DuplicateCheckBottomSheet();
        sheet.setArguments(args);
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.m2_bottom_sheet_duplicate_check, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        meTooButton = view.findViewById(R.id.priority_duplicate_me_too);
        differentButton = view.findViewById(R.id.priority_duplicate_different);
        setButtonsEnabled(false);

        String ticketId = requireArguments().getString(ARG_TICKET_ID);
        repository.getTicket(ticketId, new TicketRepository.Callback<Ticket>() {
            @Override
            public void onSuccess(Ticket ticket) {
                if (!isAdded()) {
                    return;
                }
                if (ticket == null) {
                    Toast.makeText(requireContext(), R.string.priority_duplicate_missing,
                            Toast.LENGTH_SHORT).show();
                    dismiss();
                    return;
                }
                bind(view, ticket);
            }

            @Override
            public void onError(Exception error) {
                if (isAdded()) {
                    Toast.makeText(requireContext(), getString(R.string.priority_load_failed,
                            String.valueOf(error.getMessage())), Toast.LENGTH_LONG).show();
                    dismiss();
                }
            }
        });
    }

    private void bind(View view, Ticket ticket) {
        TextView location = view.findViewById(R.id.priority_duplicate_location);
        TextView category = view.findViewById(R.id.priority_duplicate_category);
        TextView details = view.findViewById(R.id.priority_duplicate_details);
        TextView status = view.findViewById(R.id.priority_duplicate_status);

        location.setText(ticket.getLocationLabel());
        category.setText(TicketDisplay.categoryAndDepartment(requireContext(), ticket));
        details.setText(TicketDisplay.litres(requireContext(), ticket.getLitresPerDay())
                + "  ·  " + TicketDisplay.meTooCount(requireContext(), ticket.getMeTooCount()));
        TicketDisplay.bindStatusChip(status, ticket.getStatus());

        meTooButton.setOnClickListener(button -> recordMeToo(ticket));
        differentButton.setOnClickListener(button -> {
            Bundle result = baseResult(ticket, ACTION_DIFFERENT_ISSUE);
            getParentFragmentManager().setFragmentResult(RESULT_KEY, result);
            dismiss();
        });
        setButtonsEnabled(true);
    }

    private void recordMeToo(Ticket ticket) {
        setButtonsEnabled(false);
        String userId = requireArguments().getString(ARG_USER_ID);
        // TODO(Module 1): delete the temporary photo/video once a Me Too is recorded.
        // TODO(notifications): subscribe userId to this ticket's resolution updates.
        repository.recordMeToo(ticket.getId(), userId,
                new TicketRepository.Callback<MeTooResult>() {
                    @Override
                    public void onSuccess(MeTooResult outcome) {
                        if (!isAdded()) {
                            return;
                        }
                        Bundle result = baseResult(ticket, ACTION_ME_TOO);
                        result.putString(RESULT_OUTCOME, outcome.getOutcome().name());
                        getParentFragmentManager().setFragmentResult(RESULT_KEY, result);
                        dismiss();
                    }

                    @Override
                    public void onError(Exception error) {
                        if (!isAdded()) {
                            return;
                        }
                        setButtonsEnabled(true);
                        Toast.makeText(requireContext(), getString(R.string.priority_load_failed,
                                String.valueOf(error.getMessage())), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private static Bundle baseResult(Ticket ticket, String action) {
        Bundle result = new Bundle();
        result.putString(RESULT_ACTION, action);
        result.putString(RESULT_TICKET_ID, ticket.getId());
        result.putString(RESULT_LOCATION_ID, ticket.getLocationId());
        return result;
    }

    private void setButtonsEnabled(boolean enabled) {
        meTooButton.setEnabled(enabled);
        differentButton.setEnabled(enabled);
    }
}
