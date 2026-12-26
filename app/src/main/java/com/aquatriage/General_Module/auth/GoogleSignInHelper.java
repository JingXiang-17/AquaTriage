package com.aquatriage.General_Module.auth;

import android.content.Context;
import android.content.Intent;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.ActivityResultRegistry;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;

/**
 * Google Sign-In for the login and signup screens: shows the Google account
 * picker, then signs the chosen account into Firebase with its ID token.
 * The consumer receives the signed-in Google account (with name/email) so the
 * local AuthService record can be created or matched.
 */
public final class GoogleSignInHelper {

    public interface Callback {
        /** Called on the main thread with the account, or null + message on failure. */
        void onResult(@Nullable GoogleSignInAccount account, @Nullable String error);
    }

    private final GoogleSignInClient client;
    private final AppCompatActivity activity;
    // Must be created eagerly: a launcher registered in onActivityResult's
    // lifecycle window throws and never receives the result.
    private final ActivityResultLauncher<android.content.Intent> signInLauncher;

    public GoogleSignInHelper(@NonNull AppCompatActivity activity) {
        this.activity = activity;
        GoogleSignInOptions options = new GoogleSignInOptions.Builder(
                GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(activity.getString(com.aquatriage.R.string.default_web_client_id))
                .requestEmail()
                .build();
        this.client = GoogleSignIn.getClient(activity, options);
        this.signInLauncher = activity.getActivityResultRegistry().register(
                "gm_google_sign_in", new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    Intent data = result.getData();
                    try {
                        GoogleSignInAccount account = GoogleSignIn.getSignedInAccountFromIntent(data)
                                .getResult(ApiException.class);
                        if (account == null || account.getIdToken() == null) {
                            pendingCallback.onResult(null, "Google sign-in was cancelled.");
                        } else {
                            exchangeToken(account, pendingCallback);
                        }
                    } catch (ApiException e) {
                        // Surface the exact code (e.g. 10 = developer config,
                        // 12500 = missing fingerprint) so it is greppable in Logcat.
                        android.util.Log.e("AquaTriage-Auth",
                                "Google sign-in failed with status code " + e.getStatusCode(), e);
                        pendingCallback.onResult(null, "Google sign-in failed (code "
                                + e.getStatusCode() + ").");
                    }
                });
    }

    /** Callback for the in-flight picker; null while idle. */
    @Nullable
    private Callback pendingCallback;

    /** Launches the Google account picker; results arrive in the callback. */
    public void signIn(@NonNull Callback callback) {
        pendingCallback = callback;
        signInLauncher.launch(client.getSignInIntent());
    }

    /** Exchanges the Google ID token for a Firebase session. */
    private void exchangeToken(@NonNull GoogleSignInAccount account, @NonNull Callback callback) {
        AuthCredential credential = GoogleAuthProvider.getCredential(account.getIdToken(), null);
        FirebaseAuth.getInstance().signInWithCredential(credential)
                .addOnCompleteListener(activity, task -> {
                    if (task.isSuccessful()) {
                        callback.onResult(account, null);
                    } else {
                        Exception e = task.getException();
                        callback.onResult(null, "Google sign-in failed: "
                                + (e != null ? e.getMessage() : "unknown error"));
                    }
                });
    }

    /** Signs the Google account out of Firebase and clears the pick-a-account memory. */
    public static void signOut(@NonNull Context context) {
        try {
            GoogleSignIn.getClient(context, GoogleSignInOptions.DEFAULT_SIGN_IN).signOut();
        } catch (Exception ignored) {
        }
        try {
            FirebaseAuth.getInstance().signOut();
        } catch (Exception ignored) {
        }
    }
}
