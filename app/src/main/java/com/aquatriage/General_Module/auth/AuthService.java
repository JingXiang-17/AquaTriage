package com.aquatriage.General_Module.auth;

import com.aquatriage.General_Module.data.UserRepository;
import com.aquatriage.General_Module.model.Role;
import com.aquatriage.General_Module.model.User;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Login, signup, logout, password reset, profile and role management.
 * Also holds the current session (who is logged in).
 *
 * Methods that touch storage or hash passwords can take a moment, so call them from a
 * background thread (see util/Background). getCurrentUser(), isLoggedIn(), logout() and
 * restoreSession() are cheap and fine on the main thread.
 */
public class AuthService {
    public static final String DEFAULT_ADMIN_USERNAME = "admin";
    public static final String DEFAULT_ADMIN_EMAIL = "admin@example.com";
    public static final String DEFAULT_ADMIN_PASSWORD = "Admin@1234";

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_]{3,20}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UserRepository repo;
    private final SessionStore session;
    private volatile User currentUser;

    public AuthService(UserRepository repo, SessionStore session) {
        this.repo = Objects.requireNonNull(repo);
        this.session = Objects.requireNonNull(session);
    }

    /** Creates a first admin account when the store is empty, so you can always log in. */
    public synchronized void ensureDefaultAdmin() {
        if (repo.findAll().isEmpty()) {
            repo.save(User.create(DEFAULT_ADMIN_USERNAME, DEFAULT_ADMIN_EMAIL, "Administrator",
                    Role.ADMIN, PasswordHasher.hash(DEFAULT_ADMIN_PASSWORD)));
        }
    }

    // ---------- Session ----------

    public User getCurrentUser() {
        return currentUser;
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    /** Re-loads the user who was logged in before the app was closed, if any. */
    public void restoreSession() {
        if (currentUser != null) {
            return;
        }
        String id = session.getUserId();
        if (id == null) {
            return;
        }
        User user = repo.findById(id);
        if (user == null) {
            session.clear();
        } else {
            currentUser = user;
        }
    }

    public void logout() {
        currentUser = null;
        session.clear();
        // Also end the Firebase session; otherwise LoginActivity's resume check
        // sees the still-signed-in account and immediately logs the user back in.
        try {
            com.google.firebase.auth.FirebaseAuth.getInstance().signOut();
        } catch (Exception ignored) {
            // Firebase may be uninitialised for local-only accounts
        }
    }

    private void startSession(User user) {
        currentUser = user;
        session.setUserId(user.getId());
    }

    // ---------- Signup / Login ----------

    /**
     * Instant availability probe for the signup screen: true when the username
     * is free and valid-shaped. Backed by a B-tree index lookup, so it is
     * effectively constant-time regardless of user count.
     */
    public boolean isUsernameAvailable(String username) {
        username = clean(username);
        return USERNAME.matcher(username).matches() && !repo.existsByUsername(username);
    }

    /** Same probe for the email field. */
    public boolean isEmailAvailable(String email) {
        email = clean(email);
        return EMAIL.matcher(email).matches() && !repo.existsByEmail(email);
    }

    /** Self-registration always creates a STUDENT. Logs the new user in. */
    public synchronized User signup(String fullName, String username, String email,
                                    String password, String confirm) throws AuthException {
        fullName = clean(fullName);
        username = clean(username);
        email = clean(email);
        if (fullName.isEmpty()) throw new AuthException("Please enter your full name.");
        validateUsername(username);
        validateEmail(email);
        validateNewPassword(password, confirm);
        if (repo.findByUsername(username) != null) throw new AuthException("That username is already taken.");
        if (repo.findByEmail(email) != null) throw new AuthException("That email is already registered.");

        User user = User.create(username, email, fullName, Role.STUDENT, PasswordHasher.hash(password));
        repo.save(user);
        startSession(user);
        return user;
    }

    /** Resolves an email for Firebase Auth; a legacy username must exist in the local profile store. */
    public String resolveEmailForLogin(String usernameOrEmail) throws AuthException {
        String value = clean(usernameOrEmail);
        if (value.isEmpty()) throw new AuthException("Please enter your username/email.");
        if (value.contains("@")) {
            validateEmail(value);
            return value;
        }
        User user = repo.findByUsername(value);
        if (user == null) throw new AuthException("No account matches that username. Sign in with your email.");
        return user.getEmail();
    }

    /** Mirrors a Firebase-authenticated account into the existing local profile store. */
    public synchronized User loginWithFirebase(String email) throws AuthException {
        email = clean(email);
        validateEmail(email);
        User user = repo.findByEmail(email);
        if (user == null) {
            String fullName = email.substring(0, email.indexOf('@'));
            String username = uniqueGoogleUsername(email);
            user = User.create(username, email, fullName, Role.STUDENT,
                    PasswordHasher.hash("firebase:" + java.util.UUID.randomUUID()));
            repo.save(user);
        }
        startSession(user);
        return user;
    }

    /** Logs in with either username or email plus password. */
    public User login(String usernameOrEmail, String password) throws AuthException {
        usernameOrEmail = clean(usernameOrEmail);
        if (usernameOrEmail.isEmpty() || password == null || password.isEmpty()) {
            throw new AuthException("Please enter your username/email and password.");
        }
        // Emails contain '@'; usernames never do (3-20 chars of letters/digits/_).
        User user = usernameOrEmail.contains("@")
                ? repo.findByEmail(usernameOrEmail)
                : repo.findByUsername(usernameOrEmail);
        if (user == null || !PasswordHasher.verify(password, user.getPasswordHash())) {
            throw new AuthException("Invalid username/email or password.");
        }
        startSession(user);
        return user;
    }

    // ---------- Google sign-in ----------

    /**
     * Logs in (or silently signs up) with a Google account. Firebase handles the
     * credential; here we mirror it into the local user store so roles, reports
     * and rewards keep working. First-time Google users become STUDENTs with a
     * generated username; existing users are matched by email.
     */
    public synchronized User loginWithGoogle(String email, String displayName) throws AuthException {
        email = clean(email);
        if (email.isEmpty() || !EMAIL.matcher(email).matches()) {
            throw new AuthException("Google did not return a usable email address.");
        }
        User user = repo.findByEmail(email);
        if (user == null) {
            String fullName = clean(displayName).isEmpty() ? email : clean(displayName);
            String username = uniqueGoogleUsername(email);
            user = User.create(username, email, fullName, Role.STUDENT, PasswordHasher.hash("google:" + email));
            repo.save(user);
        }
        startSession(user);
        return user;
    }

    /**
     * Derives a username from the email prefix, sanitized to lowercase
     * alphanumeric + underscore (e.g. "kor.jx@gmail.com" → "kor_jx"), and
     * appends a short random numeric suffix if the base name is taken.
     */
    private String uniqueGoogleUsername(String email) {
        String base = email.substring(0, email.indexOf('@'))
                .replaceAll("[^A-Za-z0-9_]", "_").toLowerCase();
        base = base.replaceAll("_+", "_"); // collapse runs like ".." or "._"
        while (base.endsWith("_")) {
            base = base.substring(0, base.length() - 1);
        }
        if (base.length() < 3) base = (base + "user").substring(0, 3);
        if (base.length() > 14) base = base.substring(0, 14); // leave room for suffix
        if (repo.findByUsername(base) == null) {
            return base;
        }
        String candidate;
        do {
            candidate = base + "_" + (100 + (int) (Math.random() * 900));
        } while (repo.findByUsername(candidate) != null);
        return candidate;
    }

    // ---------- Password reset / change ----------

    /**
     * Demo-friendly reset: identifies the account by username OR email (the
     * identifier must match an existing account). In a real deployment, replace
     * this with an emailed one-time code or link.
     */
    public synchronized void resetPassword(String usernameOrEmail, String newPassword,
                                           String confirm) throws AuthException {
        usernameOrEmail = clean(usernameOrEmail);
        User user = usernameOrEmail.contains("@")
                ? repo.findByEmail(usernameOrEmail)
                : repo.findByUsername(usernameOrEmail);
        if (user == null) {
            throw new AuthException("No account matches that username/email.");
        }
        if (isGoogleAccount(user)) {
            // The password hash is the "google:<email>" marker, not a real
            // credential; overwriting it would silently break Google Sign-In.
            throw new AuthException("This account uses Google Sign-In. Please sign in with Google.");
        }
        validateNewPassword(newPassword, confirm);
        user.setPasswordHash(PasswordHasher.hash(newPassword));
        repo.save(user);
    }

    private static boolean isGoogleAccount(User user) {
        // Google accounts are created with the marker password "google:<email>",
        // which User.create stores hashed — so compare hashes, not prefixes.
        return user != null
                && PasswordHasher.verify("google:" + user.getEmail(), user.getPasswordHash());
    }

    public synchronized void changePassword(String currentPassword, String newPassword, String confirm)
            throws AuthException {
        User me = requireLogin();
        if (currentPassword == null || !PasswordHasher.verify(currentPassword, me.getPasswordHash())) {
            throw new AuthException("Your current password is incorrect.");
        }
        validateNewPassword(newPassword, confirm);
        me.setPasswordHash(PasswordHasher.hash(newPassword));
        repo.save(me);
    }

    // ---------- Profile ----------

    public synchronized void updateProfile(String fullName, String email) throws AuthException {
        User me = requireLogin();
        fullName = clean(fullName);
        email = clean(email);
        if (fullName.isEmpty()) throw new AuthException("Please enter your full name.");
        validateEmail(email);
        User other = repo.findByEmail(email);
        if (other != null && !other.equals(me)) throw new AuthException("That email is already registered.");
        me.setFullName(fullName);
        me.setEmail(email);
        repo.save(me);
    }

    // ---------- Admin ----------

    public List<User> listUsers() throws AuthException {
        requireAdmin();
        return repo.findAll();
    }

    public synchronized void setRole(String username, Role newRole) throws AuthException {
        User me = requireAdmin();
        User target = repo.findByUsername(username);
        if (target == null) throw new AuthException("User not found.");
        if (target.equals(me) && newRole != Role.ADMIN) {
            throw new AuthException("You cannot remove your own admin role.");
        }
        target.setRole(newRole);
        repo.save(target);
    }

    // ---------- Helpers ----------

    private User requireLogin() throws AuthException {
        User me = currentUser;
        if (me == null) throw new AuthException("You must be logged in.");
        return me;
    }

    private User requireAdmin() throws AuthException {
        User me = requireLogin();
        if (!me.isAdmin()) throw new AuthException("Admin access required.");
        return me;
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }

    private static void validateUsername(String username) throws AuthException {
        if (!USERNAME.matcher(username).matches()) {
            throw new AuthException("Username must be 3-20 characters: letters, numbers or underscore.");
        }
    }

    private static void validateEmail(String email) throws AuthException {
        if (!EMAIL.matcher(email).matches()) throw new AuthException("Please enter a valid email address.");
    }

    private static void validateNewPassword(String password, String confirm) throws AuthException {
        if (password == null || password.length() < 8) {
            throw new AuthException("Password must be at least 8 characters.");
        }
        boolean letter = false;
        boolean digit = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isLetter(c)) letter = true;
            if (Character.isDigit(c)) digit = true;
        }
        if (!letter || !digit) throw new AuthException("Password must contain at least one letter and one number.");
        if (!password.equals(confirm)) throw new AuthException("Passwords do not match.");
    }
}
