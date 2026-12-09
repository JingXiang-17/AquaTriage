package com.aquatriage.module2_priority;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.aquatriage.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;
import java.util.Optional;

/**
 * TEMPORARY demo screen for Module 2 until the base shells and Module 1 exist.
 * The two buttons stand in for "Module 1's AI returned this locationId"; the queue below is
 * the admin Queue tab. Delete this activity (and its manifest entry) once the real flow is
 * wired up.
 */
public final class PriorityDemoActivity extends AppCompatActivity {
    /** Pretend signed-in student. Will come from Firebase Auth. */
    private static final String DEMO_USER_ID = "demo_student";

    private final TicketRepository repository = TicketRepositoryProvider.get();
    private View root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.m2_activity_priority_demo);

        root = findViewById(R.id.priority_demo_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(0, systemBars.top, 0, systemBars.bottom);
            return insets;
        });

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.priority_queue_container, new AdminQueueFragment())
                    .commit();
        }

        MaterialButton existing = findViewById(R.id.priority_demo_report_existing);
        existing.setOnClickListener(view ->
                runDuplicateCheck(SampleTickets.LOCATION_WITH_OPEN_TICKET));
        MaterialButton fresh = findViewById(R.id.priority_demo_report_new);
        fresh.setOnClickListener(view ->
                runDuplicateCheck(SampleTickets.LOCATION_WITHOUT_TICKET));

        getSupportFragmentManager().setFragmentResultListener(
                DuplicateCheckBottomSheet.RESULT_KEY, this, (key, result) -> {
                    String action = result.getString(DuplicateCheckBottomSheet.RESULT_ACTION);
                    if (DuplicateCheckBottomSheet.ACTION_ME_TOO.equals(action)) {
                        showMeTooOutcome(result.getString(
                                DuplicateCheckBottomSheet.RESULT_OUTCOME));
                        refreshQueue();
                    } else {
                        show(R.string.priority_demo_different_issue);
                    }
                });
    }

    /** What Module 1 will do right after AI triage returns a locationId. */
    private void runDuplicateCheck(String locationId) {
        repository.getActiveTicketsAtLocation(locationId,
                new TicketRepository.Callback<List<Ticket>>() {
                    @Override
                    public void onSuccess(List<Ticket> tickets) {
                        Optional<Ticket> open = DuplicateChecker.findOpenTicket(tickets, locationId);
                        if (open.isPresent()) {
                            DuplicateCheckBottomSheet
                                    .newInstance(open.get().getId(), DEMO_USER_ID)
                                    .show(getSupportFragmentManager(), DuplicateCheckBottomSheet.TAG);
                        } else {
                            show(R.string.priority_demo_no_duplicate);
                        }
                    }

                    @Override
                    public void onError(Exception error) {
                        Snackbar.make(root, getString(R.string.priority_load_failed,
                                String.valueOf(error.getMessage())), Snackbar.LENGTH_LONG).show();
                    }
                });
    }

    private void showMeTooOutcome(String outcomeName) {
        MeTooResult.Outcome outcome = outcomeName == null
                ? MeTooResult.Outcome.TICKET_CLOSED : MeTooResult.Outcome.valueOf(outcomeName);
        switch (outcome) {
            case RECORDED:
                show(R.string.priority_me_too_recorded);
                break;
            case ALREADY_VOTED:
                show(R.string.priority_me_too_already_voted);
                break;
            case OWN_REPORT:
                show(R.string.priority_me_too_own_report);
                break;
            case TICKET_CLOSED:
            default:
                show(R.string.priority_me_too_closed);
                break;
        }
    }

    private void refreshQueue() {
        Fragment fragment = getSupportFragmentManager()
                .findFragmentById(R.id.priority_queue_container);
        if (fragment instanceof AdminQueueFragment) {
            ((AdminQueueFragment) fragment).refresh();
        }
    }

    private void show(@StringRes int message) {
        Snackbar.make(root, message, Snackbar.LENGTH_LONG).show();
    }
}
