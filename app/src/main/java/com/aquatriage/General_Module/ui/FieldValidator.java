package com.aquatriage.General_Module.ui;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.aquatriage.R;

import java.util.regex.Pattern;

/**
 * Auth form validation (README: flag invalid fields inline, with a specific
 * message under the field — never a lone toast on submit).
 */
public final class FieldValidator {

    private static final Pattern USERNAME =
            Pattern.compile("^[A-Za-z0-9_]{3,20}$");
    private static final Pattern EMAIL =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PASSWORD =
            Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d).{8,}$");

    private FieldValidator() {
    }

    /** @return error string resource, or 0 when valid. */
    @StringRes
    public static int username(@Nullable String value) {
        if (TextUtils.isEmpty(trim(value))) {
            return R.string.gm_err_required;
        }
        return USERNAME.matcher(trim(value)).matches()
                ? 0 : R.string.gm_err_username;
    }

    /** @return error string resource, or 0 when valid. */
    @StringRes
    public static int email(@Nullable String value) {
        if (TextUtils.isEmpty(trim(value))) {
            return R.string.gm_err_required;
        }
        return EMAIL.matcher(trim(value)).matches()
                ? 0 : R.string.gm_err_email;
    }

    /**
     * Login identifier: accepts a valid username (3-20 letters/digits/underscore)
     * or a valid email address.
     */
    @StringRes
    public static int usernameOrEmail(@Nullable String value) {
        if (TextUtils.isEmpty(trim(value))) {
            return R.string.gm_err_required;
        }
        String v = trim(value);
        if (v.contains("@")) {
            return EMAIL.matcher(v).matches() ? 0 : R.string.gm_err_email;
        }
        return USERNAME.matcher(v).matches() ? 0 : R.string.gm_err_username;
    }

    /** @return error string resource, or 0 when valid. */
    @StringRes
    public static int password(@Nullable String value) {
        if (TextUtils.isEmpty(value)) {
            return R.string.gm_err_required;
        }
        return PASSWORD.matcher(value).matches()
                ? 0 : R.string.gm_err_password;
    }

    /** @return error string resource, or 0 when valid. */
    @StringRes
    public static int required(@Nullable String value) {
        return TextUtils.isEmpty(trim(value)) ? R.string.gm_err_required : 0;
    }

    /** @return error string resource, or 0 when it matches. */
    @StringRes
    public static int confirmMatch(@Nullable String password, @Nullable String confirm) {
        if (TextUtils.isEmpty(confirm)) {
            return R.string.gm_err_required;
        }
        return password != null && password.equals(confirm)
                ? 0 : R.string.gm_err_confirm;
    }

    @NonNull
    public static String trim(@Nullable String value) {
        return value == null ? "" : value.trim();
    }
}
