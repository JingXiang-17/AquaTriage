package com.aquatriage.module2_priority;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

/**
 * Admin shell "Queue" tab (NAVIGATION.md §6.1): open tickets in priority order with
 * department and status filter chips.
 */
public final class AdminQueueFragment extends Fragment {
    private final TicketRepository repository = TicketRepositoryProvider.get();
    private QueueTicketAdapter adapter;
    private ChipGroup departmentChips;
    private ChipGroup statusChips;
    private TextView countText;
    private TextView emptyText;

    public AdminQueueFragment() {
        super(R.layout.m2_fragment_admin_queue);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        departmentChips = view.findViewById(R.id.priority_department_chips);
        statusChips = view.findViewById(R.id.priority_status_chips);
        countText = view.findViewById(R.id.priority_queue_count);
        emptyText = view.findViewById(R.id.priority_queue_empty);

        // TODO(Module 3): open AdminTicketDetailActivity instead of showing a message.
        adapter = new QueueTicketAdapter(ticket -> Snackbar.make(view,
                getString(R.string.priority_demo_row_tapped, ticket.getId()),
                Snackbar.LENGTH_SHORT).show());
        RecyclerView list = view.findViewById(R.id.priority_queue_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);

        departmentChips.setOnCheckedStateChangeListener((group, checkedIds) -> refresh());
        statusChips.setOnCheckedStateChangeListener((group, checkedIds) -> refresh());
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    /** Reloads tickets and re-applies the filters. Call after a Me Too or status change. */
    public void refresh() {
        if (getView() == null) {
            return;
        }
        repository.getActiveTickets(new TicketRepository.Callback<List<Ticket>>() {
            @Override
            public void onSuccess(List<Ticket> tickets) {
                if (getView() == null) {
                    return;
                }
                List<Ticket> shown = QueueFilter.apply(tickets, selectedDepartment(),
                        selectedStatus());
                adapter.submitList(shown);
                countText.setText(getResources().getQuantityString(
                        R.plurals.priority_queue_count, shown.size(), shown.size()));
                emptyText.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(Exception error) {
                View root = getView();
                if (root != null) {
                    Snackbar.make(root, getString(R.string.priority_load_failed,
                            String.valueOf(error.getMessage())), Snackbar.LENGTH_LONG).show();
                }
            }
        });
    }

    @Nullable
    private Department selectedDepartment() {
        int id = departmentChips.getCheckedChipId();
        if (id == R.id.priority_chip_department_jpphb) {
            return Department.JPPHB;
        }
        if (id == R.id.priority_chip_department_faculty) {
            return Department.FACULTY_FACILITIES;
        }
        if (id == R.id.priority_chip_department_kolej) {
            return Department.KOLEJ_KEDIAMAN;
        }
        return null;
    }

    private QueueFilter.StatusFilter selectedStatus() {
        int id = statusChips.getCheckedChipId();
        if (id == R.id.priority_chip_status_pending) {
            return QueueFilter.StatusFilter.PENDING;
        }
        if (id == R.id.priority_chip_status_reopened) {
            return QueueFilter.StatusFilter.REOPENED;
        }
        if (id == R.id.priority_chip_status_in_progress) {
            return QueueFilter.StatusFilter.IN_PROGRESS;
        }
        return QueueFilter.StatusFilter.ALL_ACTIVE;
    }
}
