package com.aquatriage.General_Module.auth;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.aquatriage.General_Module.model.Role;
import com.aquatriage.General_Module.model.User;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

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

    public interface UsersListener {
        void onUsersUpdated(@NonNull List<User> users);
        void onError(@NonNull Exception error);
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
        signInOrMigrate(email, password, fullName, usernameFromEmail(email), callback);
    }

    public static void signInOrMigrate(@NonNull String email, @NonNull String password,
                                       @NonNull String fullName, @NonNull String username,
                                       @NonNull AuthCallback callback) {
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
                                    createReporterProfile(user, fullName, username, profileError -> {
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
        createReporterProfile(user, fullName, usernameFromEmail(user.getEmail()), callback);
    }

    public static void createReporterProfile(@NonNull FirebaseUser user, @NonNull String fullName,
                                             @NonNull String username,
                                             @NonNull Consumer<Exception> callback) {
        if (TextUtils.isEmpty(user.getUid())) {
            callback.accept(new IllegalStateException("Account ID is missing."));
            return;
        }
        if (isSeedAdminEmail(user.getEmail())) {
            callback.accept(new IllegalStateException(
                    "The built-in admin profile must be provisioned by a project owner."));
            return;
        }
        Map<String, Object> profile = new HashMap<>();
        profile.put("uid", user.getUid());
        profile.put("email", user.getEmail() == null ? "" : user.getEmail().trim());
        profile.put("fullName", fullName.trim());
        profile.put("username", TextUtils.isEmpty(username)
                ? usernameFromEmail(user.getEmail()) : username.trim());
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
                        if (isSeedAdminEmail(user.getEmail())) {
                            callback.onSuccess("admin", "");
                            return;
                        }
                        // Self-heal: accounts created before the profile system get a
                        // default student profile on their first login.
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
                    String department = snapshot.getString("department");
                    if (isSeedAdminEmail(user.getEmail())) {
                        callback.onSuccess("admin", department == null ? "" : department.trim());
                        return;
                    }
                    String role = snapshot.getString("role");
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

    public static void readCurrentAdminProfile(@NonNull ProfileCallback callback) {
        readCurrentProfile(new ProfileCallback() {
            @Override
            public void onSuccess(@NonNull String role, @Nullable String department) {
                try {
                    requireAdminRole(role);
                    callback.onSuccess(role, department);
                } catch (IllegalStateException error) {
                    callback.onFailure(error);
                }
            }

            @Override
            public void onFailure(@NonNull Exception error) {
                callback.onFailure(error);
            }
        });
    }

    static void requireAdminRole(@NonNull String role) {
        if (!"admin".equals(role.trim().toLowerCase(Locale.ROOT))) {
            throw new IllegalStateException(
                    "This Firebase account is not provisioned as an administrator.");
        }
    }

    public static ListenerRegistration observeUsers(@NonNull UsersListener listener) {
        return FirebaseFirestore.getInstance().collection(COLLECTION_USERS)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        listener.onError(error);
                        return;
                    }
                    if (snapshot == null) {
                        listener.onError(new IllegalStateException(
                                "The user directory returned no snapshot."));
                        return;
                    }

                    List<User> users = new ArrayList<>();
                    try {
                        for (DocumentSnapshot document : snapshot.getDocuments()) {
                            Map<String, Object> data = document.getData();
                            if (data == null) {
                                throw new IllegalArgumentException("A user profile has no data.");
                            }
                            users.add(mapManagedUser(document.getId(), data));
                        }
                    } catch (IllegalArgumentException malformedProfile) {
                        listener.onError(malformedProfile);
                        return;
                    }
                    users.sort(Comparator.comparing(
                            User::getUsername, String.CASE_INSENSITIVE_ORDER));
                    listener.onUsersUpdated(users);
                });
    }

    public static void updateUserRole(@NonNull String userId, @NonNull Role role,
                                      @NonNull Consumer<Exception> callback) {
        String targetUid = userId.trim();
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (targetUid.isEmpty()) {
            callback.accept(new IllegalArgumentException("The user account ID is missing."));
            return;
        }
        if (role == null) {
            callback.accept(new IllegalArgumentException("A user role is required."));
            return;
        }
        if (currentUser == null) {
            callback.accept(new IllegalStateException("Please sign in again to manage users."));
            return;
        }
        if (targetUid.equals(currentUser.getUid())) {
            callback.accept(new IllegalArgumentException(
                    "You cannot change your own administrator role."));
            return;
        }
        FirebaseFirestore.getInstance().collection(COLLECTION_USERS)
                .document(targetUid)
                .update("role", role.name().toLowerCase(Locale.ROOT))
                .addOnSuccessListener(ignored -> callback.accept(null))
                .addOnFailureListener(callback::accept);
    }

    static User mapManagedUser(@NonNull String uid, @NonNull Map<String, Object> data) {
        String email = profileString(data, "email", "");
        String fallbackUsername = usernameFromEmail(email);
        if (fallbackUsername.isEmpty()) fallbackUsername = uid;
        String username = profileString(data, "username", fallbackUsername);
        if (username.isEmpty()) username = fallbackUsername;
        String fullName = profileString(data, "fullName", username);
        if (fullName.isEmpty()) fullName = username;

        Role role;
        if (isSeedAdminEmail(email)) {
            role = Role.ADMIN;
        } else {
            Object roleValue = data.get("role");
            if (!(roleValue instanceof String)) {
                throw new IllegalArgumentException("A user profile is missing a valid role.");
            }
            switch (((String) roleValue).trim().toLowerCase(Locale.ROOT)) {
                case "student":
                    role = Role.STUDENT;
                    break;
                case "staff":
                    role = Role.STAFF;
                    break;
                case "admin":
                    role = Role.ADMIN;
                    break;
                default:
                    throw new IllegalArgumentException("A user profile has an unsupported role.");
            }
        }
        // The admin directory never downloads password hashes.
        return new User(uid, username, email, fullName, role, "");
    }

    private static String profileString(Map<String, Object> data, String field, String fallback) {
        Object value = data.get(field);
        if (value == null) return fallback;
        if (!(value instanceof String)) {
            throw new IllegalArgumentException("A user profile has an invalid " + field + ".");
        }
        return ((String) value).trim();
    }

    private static String usernameFromEmail(@Nullable String email) {
        if (email == null || email.trim().isEmpty()) return "";
        String trimmedEmail = email.trim();
        int separator = trimmedEmail.indexOf('@');
        return separator > 0 ? trimmedEmail.substring(0, separator) : trimmedEmail;
    }

    private static boolean isSeedAdminEmail(@Nullable String email) {
        return AuthService.DEFAULT_ADMIN_EMAIL.equalsIgnoreCase(email);
    }

    public static void signOut() {
        try { FirebaseAuth.getInstance().signOut(); } catch (Exception ignored) { }
    }
}
