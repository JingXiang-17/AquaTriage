package com.aquatriage.General_Module.auth;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.aquatriage.General_Module.model.Role;
import com.aquatriage.General_Module.model.User;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class FirestoreRoleStoreTest {
    @Test
    public void isSeedAdminEmail_matchesOnlyDemoIdentityIgnoringCase() {
        assertTrue(FirestoreRoleStore.isSeedAdminEmail("ADMIN@EXAMPLE.COM"));
        assertFalse(FirestoreRoleStore.isSeedAdminEmail("admin@example.com.attacker"));
        assertFalse(FirestoreRoleStore.isSeedAdminEmail(null));
    }

    @Test
    public void mapManagedUser_mapsProfileAndUsesFirebaseUid() {
        Map<String, Object> profile = new HashMap<>();
        profile.put("email", "jane@example.com");
        profile.put("fullName", "Jane Doe");
        profile.put("username", "janed");
        profile.put("role", "staff");

        User user = FirestoreRoleStore.mapManagedUser("firebase-uid", profile);

        assertEquals("firebase-uid", user.getId());
        assertEquals("janed", user.getUsername());
        assertEquals("Jane Doe", user.getFullName());
        assertEquals("jane@example.com", user.getEmail());
        assertEquals(Role.STAFF, user.getRole());
        assertEquals("", user.getPasswordHash());
    }

    @Test
    public void mapManagedUser_treatsDemoSeedAdminAsAdminRegardlessOfStoredRole() {
        Map<String, Object> profile = new HashMap<>();
        profile.put("email", "ADMIN@EXAMPLE.COM");
        profile.put("role", "student");

        User user = FirestoreRoleStore.mapManagedUser("seed-admin-uid", profile);

        assertEquals(Role.ADMIN, user.getRole());
    }

    @Test
    public void mapManagedUser_legacyProfileFallsBackToEmailPrefix() {
        Map<String, Object> profile = new HashMap<>();
        profile.put("email", "legacy@example.com");
        profile.put("role", "student");

        User user = FirestoreRoleStore.mapManagedUser("legacy-uid", profile);

        assertEquals("legacy", user.getUsername());
        assertEquals("legacy", user.getFullName());
    }

    @Test
    public void mapManagedUser_rejectsUnknownRole() {
        Map<String, Object> profile = new HashMap<>();
        profile.put("email", "jane@example.com");
        profile.put("role", "superuser");

        try {
            FirestoreRoleStore.mapManagedUser("firebase-uid", profile);
            fail("Expected unsupported roles to be rejected.");
        } catch (IllegalArgumentException expected) {
            assertEquals("A user profile has an unsupported role.", expected.getMessage());
        }
    }

    @Test
    public void requireAdminRole_rejectsStudentProfile() {
        try {
            FirestoreRoleStore.requireAdminRole("student");
            fail("A student Firestore profile must not be accepted as an admin.");
        } catch (IllegalStateException expected) {
            assertEquals("This Firebase account is not provisioned as an administrator.",
                    expected.getMessage());
        }
    }

    @Test
    public void requireAdminRole_acceptsAdminProfileIgnoringCase() {
        FirestoreRoleStore.requireAdminRole("ADMIN");
    }
}
