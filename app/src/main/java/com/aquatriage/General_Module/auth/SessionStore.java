package com.aquatriage.General_Module.auth;

/** Remembers which user is logged in, so the user stays logged in after the app restarts. */
public interface SessionStore {
    /** @return the logged-in user's id, or null if nobody is logged in. */
    String getUserId();

    void setUserId(String userId);

    void clear();
}
