package com.aquatriage.General_Module.ui;

import android.content.Context;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.animation.Animation;
import android.view.animation.TranslateAnimation;

import androidx.annotation.NonNull;

/**
 * Critical-error shake for auth fields: a short horizontal translation.
 * Skipped entirely when system animations are disabled (accessibility).
 */
public final class Shake {

    private Shake() {
    }

    public static void shake(@NonNull Context context, @NonNull android.view.View view) {
        if (areAnimationsDisabled(context)) {
            return;
        }
        view.clearAnimation();
        TranslateAnimation shake = new TranslateAnimation(
                Animation.RELATIVE_TO_SELF, 0f,
                Animation.RELATIVE_TO_SELF, 0.03f,
                Animation.RELATIVE_TO_SELF, 0f,
                Animation.RELATIVE_TO_SELF, 0f);
        shake.setDuration(70);
        shake.setRepeatMode(Animation.REVERSE);
        shake.setRepeatCount(3);
        shake.setStartTime(SystemClock.uptimeMillis());
        view.startAnimation(shake);
    }

    private static boolean areAnimationsDisabled(@NonNull Context context) {
        return Settings.Global.getFloat(
                context.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
    }
}
