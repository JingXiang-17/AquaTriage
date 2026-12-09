package com.example.coremodule.util;

import android.view.View;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.coremodule.R;
import com.example.coremodule.auth.AuthException;

/** Small helpers shared by all screens. */
public final class UiUtil {
    private UiUtil() {
    }

    /** Text of an input field, never null. */
    public static String text(TextView view) {
        CharSequence c = view.getText();
        return c == null ? "" : c.toString();
    }

    public static void error(TextView view, String message) {
        view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.error));
        view.setText(message);
        view.setVisibility(View.VISIBLE);
    }

    public static void success(TextView view, String message) {
        view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.success));
        view.setText(message);
        view.setVisibility(View.VISIBLE);
    }

    public static void clear(TextView view) {
        view.setText("");
    }

    /** Auth problems carry a friendly message; anything else gets a generic one. */
    public static String messageOf(Exception e) {
        if (e instanceof AuthException && e.getMessage() != null) {
            return e.getMessage();
        }
        return "Something went wrong. Please try again.";
    }
}
