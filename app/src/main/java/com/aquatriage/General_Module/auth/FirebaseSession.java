package com.aquatriage.General_Module.auth;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * Invisible anonymous Firebase session, separate from the local AuthService
 * login: modules 1 and 3 tag and query "my reports" with the Firebase uid.
 * Never blocks or fails the login flow — offline sign-ins retry on the next
 * app start via CoreApp, and failures surface only where the data is needed.
 */
public final class FirebaseSession {

    private FirebaseSession() {
    }

    /**
     * Signs in anonymously if not already signed in, then runs the callback.
     * The callback always runs — on failure it just runs without a session.
     */
    public static void ensureSignedIn(@NonNull Context context, @Nullable Runnable onComplete) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            try {
                FirebaseApp.initializeApp(context);
            } catch (Exception ignored) {
                // sign-in below degrades to callback-only
            }
        }
        try {
            FirebaseAuth auth = FirebaseAuth.getInstance();
            if (auth.getCurrentUser() != null) {
                run(onComplete);
                return;
            }
            auth.signInAnonymously()
                    .addOnCompleteListener(task -> run(onComplete));
        } catch (Exception e) {
            run(onComplete);
        }
    }

    /** Current Firebase uid, or null when no anonymous session exists yet. */
    @Nullable
    public static String currentUid() {
        FirebaseUser user = currentUser();
        return user != null ? user.getUid() : null;
    }

    /** Current anonymous Firebase user, or null. */
    @Nullable
    public static FirebaseUser currentUser() {
        try {
            return FirebaseAuth.getInstance().getCurrentUser();
        } catch (Exception e) {
            return null;
        }
    }

    private static void run(@Nullable Runnable callback) {
        if (callback != null) {
            callback.run();
        }
    }
}
