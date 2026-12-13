package com.aquatriage.General_Module.auth;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.aquatriage.General_Module.data.UserRepository;
import com.aquatriage.General_Module.model.Role;
import com.aquatriage.General_Module.model.User;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Plain JVM tests for the login / signup / roles logic. Run with: ./gradlew test */
public class AuthServiceTest {

    // ---- in-memory fakes, so no Android or database is needed ----
    private static class MemoryRepo implements UserRepository {
        final Map<String, User> users = new LinkedHashMap<>();

        @Override public List<User> findAll() { return new ArrayList<>(users.values()); }
        @Override public User findById(String id) { return users.get(id); }
        @Override public User findByUsername(String name) {
            for (User u : users.values()) if (u.getUsername().equalsIgnoreCase(name)) return u;
            return null;
        }
        @Override public User findByEmail(String email) {
            for (User u : users.values()) if (u.getEmail().equalsIgnoreCase(email)) return u;
            return null;
        }
        @Override public void save(User user) { users.put(user.getId(), user); }
    }

    private static class MemorySession implements SessionStore {
        String id;
        @Override public String getUserId() { return id; }
        @Override public void setUserId(String userId) { id = userId; }
        @Override public void clear() { id = null; }
    }

    private interface Action { void run() throws Exception; }

    private static void expectError(String expectedMessage, Action action) {
        try {
            action.run();
            fail("Expected AuthException: " + expectedMessage);
        } catch (AuthException e) {
            assertEquals(expectedMessage, e.getMessage());
        } catch (Exception e) {
            fail("Unexpected exception: " + e);
        }
    }

    private MemoryRepo repo;
    private MemorySession session;
    private AuthService auth;

    @Before
    public void setUp() {
        repo = new MemoryRepo();
        session = new MemorySession();
        auth = new AuthService(repo, session);
        auth.ensureDefaultAdmin();
    }

    @Test
    public void defaultAdminIsCreatedOnlyOnce() {
        auth.ensureDefaultAdmin();
        assertEquals(1, repo.users.size());
    }

    @Test
    public void loginSavesSessionAndLogoutClearsIt() throws Exception {
        User admin = auth.login("admin", AuthService.DEFAULT_ADMIN_PASSWORD);
        assertTrue(admin.isAdmin());
        assertTrue(auth.isLoggedIn());
        assertNotNull(session.getUserId());

        auth.logout();
        assertFalse(auth.isLoggedIn());
        assertNull(session.getUserId());
    }

    @Test
    public void loginRejectsBadCredentials() {
        expectError("Invalid username or password.", () -> auth.login("admin", "wrong"));
        expectError("Invalid username or password.", () -> auth.login("nobody", "Admin@1234"));
        expectError("Please enter your username and password.", () -> auth.login("", ""));
    }

    @Test
    public void signupCreatesLoggedInStudent() throws Exception {
        User u = auth.signup("Sara Ali", "sara_1", "sara@example.com", "Passw0rd!", "Passw0rd!");
        assertEquals(Role.STUDENT, u.getRole());
        assertTrue(auth.isLoggedIn());
        assertEquals(session.getUserId(), u.getId());
    }

    @Test
    public void signupRejectsDuplicatesAndInvalidInput() throws Exception {
        auth.signup("Sara Ali", "sara_1", "sara@example.com", "Passw0rd!", "Passw0rd!");
        expectError("That username is already taken.",
                () -> auth.signup("X", "SARA_1", "other@example.com", "Passw0rd!", "Passw0rd!"));
        expectError("That email is already registered.",
                () -> auth.signup("X", "other", "SARA@example.com", "Passw0rd!", "Passw0rd!"));
        expectError("Username must be 3-20 characters: letters, numbers or underscore.",
                () -> auth.signup("X", "no spaces", "a@example.com", "Passw0rd!", "Passw0rd!"));
        expectError("Please enter a valid email address.",
                () -> auth.signup("X", "other", "not-an-email", "Passw0rd!", "Passw0rd!"));
        expectError("Password must be at least 8 characters.",
                () -> auth.signup("X", "other", "a@example.com", "short1", "short1"));
        expectError("Password must contain at least one letter and one number.",
                () -> auth.signup("X", "other", "a@example.com", "onlyletters", "onlyletters"));
        expectError("Passwords do not match.",
                () -> auth.signup("X", "other", "a@example.com", "Passw0rd!", "Different1"));
    }

    @Test
    public void studentCannotUseAdminFunctions() throws Exception {
        auth.signup("Sara Ali", "sara_1", "sara@example.com", "Passw0rd!", "Passw0rd!");
        expectError("Admin access required.", () -> auth.listUsers());
        expectError("Admin access required.", () -> auth.setRole("sara_1", Role.ADMIN));
    }

    @Test
    public void profileAndPasswordCanBeChanged() throws Exception {
        auth.signup("Sara Ali", "sara_1", "sara@example.com", "Passw0rd!", "Passw0rd!");
        auth.updateProfile("Sara B", "sara2@example.com");
        assertEquals("Sara B", repo.findByUsername("sara_1").getFullName());

        expectError("Your current password is incorrect.",
                () -> auth.changePassword("wrong", "NewPass123", "NewPass123"));
        auth.changePassword("Passw0rd!", "NewPass123", "NewPass123");
        auth.logout();
        assertEquals("sara_1", auth.login("sara_1", "NewPass123").getUsername());
    }

    @Test
    public void resetPasswordNeedsMatchingEmail() throws Exception {
        auth.signup("Sara Ali", "sara_1", "sara@example.com", "Passw0rd!", "Passw0rd!");
        auth.logout();
        expectError("No account matches that username and email.",
                () -> auth.resetPassword("sara_1", "wrong@example.com", "Reset1234", "Reset1234"));
        auth.resetPassword("SARA_1", "sara@example.com", "Reset1234", "Reset1234");
        assertEquals("sara_1", auth.login("sara_1", "Reset1234").getUsername());
    }

    @Test
    public void adminCanChangeRolesButNotDemoteSelf() throws Exception {
        auth.signup("Sara Ali", "sara_1", "sara@example.com", "Passw0rd!", "Passw0rd!");
        auth.logout();
        auth.login("admin", AuthService.DEFAULT_ADMIN_PASSWORD);

        assertEquals(2, auth.listUsers().size());
        auth.setRole("sara_1", Role.ADMIN);
        assertTrue(repo.findByUsername("sara_1").isAdmin());

        expectError("You cannot remove your own admin role.", () -> auth.setRole("admin", Role.STUDENT));
        expectError("User not found.", () -> auth.setRole("ghost", Role.ADMIN));
    }

    @Test
    public void sessionIsRestoredAfterRestart() throws Exception {
        auth.login("admin", AuthService.DEFAULT_ADMIN_PASSWORD);

        AuthService afterRestart = new AuthService(repo, session);
        assertFalse(afterRestart.isLoggedIn());
        afterRestart.restoreSession();
        assertTrue(afterRestart.isLoggedIn());
        assertEquals("admin", afterRestart.getCurrentUser().getUsername());
    }

    @Test
    public void staleSessionIsCleared() {
        session.setUserId("does-not-exist");
        AuthService fresh = new AuthService(repo, session);
        fresh.restoreSession();
        assertFalse(fresh.isLoggedIn());
        assertNull(session.getUserId());
    }

    @Test
    public void passwordHasherVerifiesOnlyTheRightPassword() {
        String stored = PasswordHasher.hash("abc12345");
        assertTrue(PasswordHasher.verify("abc12345", stored));
        assertFalse(PasswordHasher.verify("abc12346", stored));
        assertFalse(PasswordHasher.verify("abc12345", "garbage"));
    }
}
