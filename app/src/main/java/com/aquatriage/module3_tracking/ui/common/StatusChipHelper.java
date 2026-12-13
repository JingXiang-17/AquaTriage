package com.aquatriage.module3_tracking.ui.common;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.google.android.material.chip.Chip;
import com.aquatriage.R;
import com.aquatriage.module3_tracking.model.TicketStatus;

/**
 * Applies DESIGN.md Â§15 status chip styling consistently across lists and detail screens:
 * tinted fill + semantic icon + #0E2340 navy 12sp bold text (+ 1dp stroke for Pending Sync).
 */
public final class StatusChipHelper {

    private StatusChipHelper() {
    }

    public static void bind(@NonNull Chip chip, @NonNull TicketStatus status) {
        Context context = chip.getContext();

        chip.setText(status.getLabelResId());
        chip.setTextColor(ContextCompat.getColor(context, R.color.aqua_navy));

        int bgColor = ContextCompat.getColor(context, status.getChipBackgroundColorRes());
        chip.setChipBackgroundColor(ColorStateList.valueOf(bgColor));

        Drawable icon = ContextCompat.getDrawable(context, status.getIconDrawableRes());
        chip.setChipIcon(icon);
        int iconTint = ContextCompat.getColor(context, status.getIconTintColorRes());
        chip.setChipIconTint(ColorStateList.valueOf(iconTint));
        chip.setChipIconVisible(true);

        int strokeColor = ContextCompat.getColor(context, status.getChipStrokeColorRes());
        float strokeWidth = context.getResources().getDimension(status.getChipStrokeWidthRes());
        chip.setChipStrokeColor(ColorStateList.valueOf(strokeColor));
        chip.setChipStrokeWidth(strokeWidth);
    }
}
