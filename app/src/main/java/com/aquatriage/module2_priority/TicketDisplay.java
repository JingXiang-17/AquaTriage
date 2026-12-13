package com.aquatriage.module2_priority;

import android.content.Context;
import android.content.res.ColorStateList;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;

import com.aquatriage.R;

import java.text.NumberFormat;
import java.util.Locale;

/** Turns ticket values into labels and chip colours (DESIGN.md §15). */
final class TicketDisplay {
    private TicketDisplay() {
    }

    @StringRes
    static int statusLabel(TicketStatus status) {
        switch (status) {
            case VERIFIED:
                return R.string.priority_status_verified;
            case IN_PROGRESS:
                return R.string.priority_status_in_progress;
            case RESOLVED:
                return R.string.priority_status_resolved;
            case REOPENED:
                return R.string.priority_status_reopened;
            case PENDING:
            default:
                return R.string.priority_status_pending;
        }
    }

    @ColorRes
    static int statusChipFill(TicketStatus status) {
        switch (status) {
            case VERIFIED:
                return R.color.aqua_blue_tint;
            case IN_PROGRESS:
                return R.color.aqua_amber_tint;
            case RESOLVED:
                return R.color.aqua_success_tint;
            case REOPENED:
                return R.color.aqua_error_tint;
            case PENDING:
            default:
                return R.color.aqua_neutral_tint;
        }
    }

    @StringRes
    static int departmentLabel(Department department) {
        switch (department) {
            case FACULTY_FACILITIES:
                return R.string.priority_department_faculty;
            case KOLEJ_KEDIAMAN:
                return R.string.priority_department_kolej;
            case JPPHB:
            default:
                return R.string.priority_department_jpphb;
        }
    }

    @StringRes
    static int priorityLabel(PriorityLevel level) {
        switch (level) {
            case HIGH:
                return R.string.priority_level_high;
            case MEDIUM:
                return R.string.priority_level_medium;
            case LOW:
            default:
                return R.string.priority_level_low;
        }
    }

    static void bindStatusChip(TextView chip, TicketStatus status) {
        Context context = chip.getContext();
        chip.setText(statusLabel(status));
        chip.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(context, statusChipFill(status))));
    }

    static String litres(Context context, int litresPerDay) {
        if (litresPerDay == 0) {
            return context.getString(R.string.priority_no_water_loss);
        }
        String number = NumberFormat.getIntegerInstance(Locale.getDefault()).format(litresPerDay);
        return context.getString(R.string.priority_litres_per_day, number);
    }

    static String score(Context context, Ticket ticket) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.getDefault());
        format.setMaximumFractionDigits(1);
        return context.getString(R.string.priority_score,
                format.format(PriorityCalculator.calculateScore(ticket)));
    }

    static String meTooCount(Context context, int count) {
        return context.getResources().getQuantityString(
                R.plurals.priority_me_too_count, count, count);
    }

    static String categoryAndDepartment(Context context, Ticket ticket) {
        return context.getString(R.string.priority_category_department,
                ticket.getCategory(), context.getString(departmentLabel(ticket.getDepartment())));
    }
}
