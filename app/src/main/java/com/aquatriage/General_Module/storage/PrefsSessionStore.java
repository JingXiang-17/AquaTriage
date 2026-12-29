package com.aquatriage.General_Module.storage;

import android.content.Context;
import android.content.SharedPreferences;

import com.aquatriage.General_Module.auth.SessionStore;

/** Remembers the logged-in user's id in SharedPreferences. */
public class PrefsSessionStore implements SessionStore {
    private static final String PREFS = "core_session";
    private static final String KEY_USER_ID = "user_id";

    private final SharedPreferences prefs;

    public PrefsSessionStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @Override
    public String getUserId() {
        return prefs.getString(KEY_USER_ID, null);
    }

    @Override
    public void setUserId(String userId) {
        prefs.edit().putString(KEY_USER_ID, userId).apply();
    }

    @Override
    public void clear() {
        prefs.edit().remove(KEY_USER_ID).apply();
    }

    /** Profile photo path per user (private storage); null when none. */
    public String getAvatarPath(String userId) {
        return prefs.getString("avatar_" + userId, null);
    }

    public void setAvatarPath(String userId, String path) {
        prefs.edit().putString("avatar_" + userId, path).apply();
    }

    /** Remembers the last routed role so cold starts restore the session
     *  (including the admin role) without re-querying Firestore. */
    public String getLastRole() {
        return prefs.getString("last_role", null);
    }

    public String getLastDepartment() {
        return prefs.getString("last_department", null);
    }

    public void setLastSession(String role, String department) {
        prefs.edit().putString("last_role", role)
                .putString("last_department", department == null ? "" : department)
                .apply();
    }
}
