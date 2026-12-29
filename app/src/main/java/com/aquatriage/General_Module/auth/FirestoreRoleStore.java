package com.aquatriage.General_Module.auth;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Firestore-backed account role and department source. */
public final class FirestoreRoleStore {
    public static final String COLLECTION_USERS = "users";

    public interface ProfileCallback {
        void onSuccess(@NonNull String role, @Nullable String department);
        void onFailure(@NonNull Exception error);
    }

    public interface AuthCallback {
        void onSuccess(@NonNull FirebaseUser user, boolean newlyCreated);
        void onFailure(@NonNull Exception error);
    }

    private FirestoreRoleStore() { }

    /** True when sign-in failed because the Firebase account may not exist yet. */
    private static boolean mayBeNewAccount(@NonNull Exception error) {
        android.util.Log.w("AquaTriage-Auth", "Firebase sign-in failed", error);
        if (!(error instanceof FirebaseAuthException)) return false;
        String code = ((FirebaseAuthException) error).getErrorCode();
        // Email enumeration protection reports a missing account as an invalid credential
        return "ERROR_USER_NOT_FOUND".equals(code)
                || "ERROR_INVALID_CREDENTIAL".equals(code)
                || "ERROR_INVALID_LOGIN_CREDENTIALS".equals(code);
    }

    /** Email/password login. Legacy local users are migrated to Firebase Auth on their first valid login. */
    public static void signInOrMigrate(@NonNull String email, @NonNull String password,
                                       @NonNull String fullName, @NonNull AuthCallback callback) {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        auth.signInWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user == null) callback.onFailure(new IllegalStateException("Firebase did not return an account."));
                    else callback.onSuccess(user, false);
                })
                .addOnFailureListener(error -> {
                    boolean missingUser = mayBeNewAccount(error);
                    if (!missingUser) {
                        callback.onFailure(error);
                        return;
                    }
                    auth.createUserWithEmailAndPassword(email.trim(), password)
                            .addOnSuccessListener(result -> {
                                FirebaseUser user = result.getUser();
                                if (user == null) {
                                    callback.onFailure(new IllegalStateException("Firebase did not return the new account."));
                                } else {
                                    createReporterProfile(user, fullName, profileError -> {
                                        if (profileError == null) callback.onSuccess(user, true);
                                        else {
                                            user.delete().addOnCompleteListener(ignored -> {
                                                auth.signOut();
                                                callback.onFailure(profileError);
                                            });
                                        }
                                    });
                                }
                            })
                            .addOnFailureListener(callback::onFailure);
                });
    }

    /**
     * Authenticates the legacy default admin identity. If it has not yet been migrated,
     * creates only the Firebase Auth identity; role and department remain Console-managed.
     */
    public static void signInOrCreateAdminIdentity(@NonNull String email, @NonNull String password,
                                                   @NonNull AuthCallback callback) {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        auth.signInWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user == null) callback.onFailure(
                            new IllegalStateException("Firebase did not return an account."));
                    else callback.onSuccess(user, false);
                })
                .addOnFailureListener(error -> {
                    boolean missingUser = mayBeNewAccount(error);
                    if (!missingUser) {
                        callback.onFailure(error);
                        return;
                    }
                    auth.createUserWithEmailAndPassword(email.trim(), password)
                            .addOnSuccessListener(result -> {
                                FirebaseUser user = result.getUser();
                                if (user == null) callback.onFailure(
                                        new IllegalStateException("Firebase did not return the new account."));
                                else callback.onSuccess(user, true);
                            })
                            .addOnFailureListener(callback::onFailure);
                });
    }

    /** Registers a Firebase email account and creates its default student profile. */
    public static void registerReporterAccount(@NonNull String email, @NonNull String password,
                                               @NonNull String fullName,
                                               @NonNull AuthCallback callback) {
        FirebaseAuth.getInstance().createUserWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user == null) {
                        callback.onFailure(new IllegalStateException("Firebase did not return the new account."));
                        return;
                    }
                    createReporterProfile(user, fullName, profileError -> {
                        if (profileError == null) callback.onSuccess(user, true);
                        else user.delete().addOnCompleteListener(ignored -> {
                            FirebaseAuth.getInstance().signOut();
                            callback.onFailure(profileError);
                        });
                    });
                })
                .addOnFailureListener(callback::onFailure);
    }

    /** Writes a default student profile for a newly registered Firebase account. */
    public static void createReporterProfile(@NonNull FirebaseUser user, @NonNull String fullName,
                                             @NonNull java.util.function.Consumer<Exception> callback) {
        if (TextUtils.isEmpty(user.getUid())) {
            callback.accept(new IllegalStateException("Account ID is missing."));
            return;
        }
        Map<String, Object> profile = new HashMap<>();
        profile.put("uid", user.getUid());
        profile.put("email", user.getEmail() == null ? "" : user.getEmail().trim());
        profile.put("fullName", fullName.trim());
        profile.put("role", "student");
        profile.put("department", "");
        profile.put("createdAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        FirebaseFirestore.getInstance().collection(COLLECTION_USERS).document(user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        callback.accept(null);
                    } else {
                        FirebaseFirestore.getInstance().collection(COLLECTION_USERS).document(user.getUid())
                                .set(profile).addOnSuccessListener(ignored -> callback.accept(null))
                                .addOnFailureListener(callback::accept);
                    }
                })
                .addOnFailureListener(callback::accept);
    }

    public static void readCurrentProfile(@NonNull ProfileCallback callback) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || user.isAnonymous()) {
            callback.onFailure(new IllegalStateException("Please sign in again to verify your account."));
            return;
        }
        FirebaseFirestore.getInstance().collection(COLLECTION_USERS).document(user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        // Self-heal: accounts created before the profile system get a
                        // default student profile on their first login (rules allow
                        // self-creation with uid match + student role only).
                        createReporterProfile(user,
                                user.getEmail() == null ? "" : user.getEmail(),
                                profileError -> {
                                    if (profileError != null) {
                                        callback.onFailure(new IllegalStateException(
                                                "Your account profile is missing. Contact an administrator."));
                                        return;
                                    }
                                    callback.onSuccess("student", "");
                                });
                        return;
                    }
                    String role = snapshot.getString("role");
                    String department = snapshot.getString("department");
                    if (role == null) {
                        callback.onFailure(new IllegalStateException("Your account role is missing. Contact an administrator."));
                        return;
                    }
                    String normalized = role.trim().toLowerCase(Locale.ROOT);
                    if (!"student".equals(normalized) && !"staff".equals(normalized)
                            && !"admin".equals(normalized)) {
                        callback.onFailure(new IllegalStateException("Your account role is not recognized. Contact an administrator."));
                        return;
                    }
                    callback.onSuccess(normalized, department == null ? "" : department.trim());
                })
                .addOnFailureListener(callback::onFailure);
    }

    public static void signOut() {
        try { FirebaseAuth.getInstance().signOut(); } catch (Exception ignored) { }
    }
}
