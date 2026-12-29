package com.aquatriage.module3_tracking.model;

import androidx.annotation.ColorRes;
import androidx.annotation.DimenRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.aquatriage.R;

/**
 * Lifecycle state machine for AquaTriage defect reports.
 * Maps each status to its display label, DESIGN.md chip colors, icon, stroke, and timeline step.
 */
public enum TicketStatus {

    PENDING_SYNC(
            "PENDING_SYNC",
            "Pending Sync",
            R.string.status_pending_sync,
            R.color.chip_pending_bg,
            R.color.m3_aqua_slate,
            R.color.m3_aqua_slate,
            R.dimen.stroke_width_thin,
            R.drawable.ic_cloud_upload,
            0
    ),
    PENDING(
            "PENDING",
            "Pending",
            R.string.status_pending,
            R.color.chip_pending_bg,
            R.color.m3_aqua_slate,
            R.color.chip_pending_bg,
            R.dimen.stroke_width_none,
            R.drawable.ic_schedule,
            1
    ),
    VERIFIED(
            "VERIFIED",
            "Verified",
            R.string.status_verified,
            R.color.chip_verified_bg,
            R.color.m3_aqua_blue,
            R.color.chip_verified_bg,
            R.dimen.stroke_width_none,
            R.drawable.ic_check_circle,
            2
    ),
    IN_PROGRESS(
            "IN_PROGRESS",
            "In Progress",
            R.string.status_in_progress,
            R.color.chip_in_progress_bg,
            R.color.aqua_teal,
            R.color.chip_in_progress_bg,
            R.dimen.stroke_width_none,
            R.drawable.ic_build,
            3
    ),
    RESOLVED(
            "RESOLVED",
            "Resolved",
            R.string.status_resolved,
            R.color.chip_resolved_bg,
            R.color.aqua_success,
            R.color.chip_resolved_bg,
            R.dimen.stroke_width_none,
            R.drawable.ic_done_all,
            4
    ),
    REOPENED(
            "REOPENED",
            "Reopened",
            R.string.status_reopened,
            R.color.chip_reopened_bg,
            R.color.aqua_error,
            R.color.chip_reopened_bg,
            R.dimen.stroke_width_none,
            R.drawable.ic_refresh,
            1
    ),
    REJECTED(
            "REJECTED",
            "Rejected",
            R.string.status_rejected,
            R.color.chip_reopened_bg,
            R.color.aqua_error,
            R.color.chip_reopened_bg,
            R.dimen.stroke_width_none,
            R.drawable.ic_close,
            1
    );

    private final String value;
    private final String displayLabel;
    @StringRes
    private final int labelResId;
    @ColorRes
    private final int chipBackgroundColorRes;
    @ColorRes
    private final int iconTintColorRes;
    @ColorRes
    private final int chipStrokeColorRes;
    @DimenRes
    private final int chipStrokeWidthRes;
    @DrawableRes
    private final int iconDrawableRes;
    private final int timelineStepIndex;

    TicketStatus(
            @NonNull String value,
            @NonNull String displayLabel,
            @StringRes int labelResId,
            @ColorRes int chipBackgroundColorRes,
            @ColorRes int iconTintColorRes,
            @ColorRes int chipStrokeColorRes,
            @DimenRes int chipStrokeWidthRes,
            @DrawableRes int iconDrawableRes,
            int timelineStepIndex
    ) {
        this.value = value;
        this.displayLabel = displayLabel;
        this.labelResId = labelResId;
        this.chipBackgroundColorRes = chipBackgroundColorRes;
        this.iconTintColorRes = iconTintColorRes;
        this.chipStrokeColorRes = chipStrokeColorRes;
        this.chipStrokeWidthRes = chipStrokeWidthRes;
        this.iconDrawableRes = iconDrawableRes;
        this.timelineStepIndex = timelineStepIndex;
    }

    @NonNull
    public String getValue() {
        return value;
    }

    @NonNull
    public String getDisplayLabel() {
        return displayLabel;
    }

    @StringRes
    public int getLabelResId() {
        return labelResId;
    }

    @ColorRes
    public int getChipBackgroundColorRes() {
        return chipBackgroundColorRes;
    }

    @ColorRes
    public int getIconTintColorRes() {
        return iconTintColorRes;
    }

    @ColorRes
    public int getChipStrokeColorRes() {
        return chipStrokeColorRes;
    }

    @DimenRes
    public int getChipStrokeWidthRes() {
        return chipStrokeWidthRes;
    }

    @DrawableRes
    public int getIconDrawableRes() {
        return iconDrawableRes;
    }

    public int getTimelineStepIndex() {
        return timelineStepIndex;
    }

    /**
     * Checks whether transitioning from the current status to {@code target} is valid
     * in the AquaTriage ticket lifecycle.
     */
    public boolean canTransitionTo(@NonNull TicketStatus target) {
        if (this == target) {
            return true;
        }
        switch (this) {
            case PENDING_SYNC:
                return target == PENDING;
            case PENDING:
                return target == VERIFIED || target == REJECTED;
            case VERIFIED:
                return target == IN_PROGRESS;
            case IN_PROGRESS:
                return target == RESOLVED;
            case REOPENED:
                return target == VERIFIED;
            case RESOLVED:
                return target == REOPENED;
            default:
                return false;
        }
    }

    @NonNull
    public static TicketStatus fromValue(@Nullable String rawValue) {
        if (rawValue == null || rawValue.trim().isEmpty()) {
            return PENDING;
        }
        String normalized = rawValue.trim().toUpperCase().replace(' ', '_').replace('-', '_');
        for (TicketStatus status : values()) {
            if (status.value.equals(normalized)
                    || status.displayLabel.toUpperCase().replace(' ', '_').equals(normalized)) {
                return status;
            }
        }
        return PENDING;
    }
}
