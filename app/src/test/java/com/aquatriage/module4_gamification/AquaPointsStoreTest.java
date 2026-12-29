package com.aquatriage.module4_gamification;

import com.aquatriage.General_Module.model.Role;
import com.aquatriage.General_Module.model.User;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class AquaPointsStoreTest {

    @Test
    public void accountUsesFirebaseUidInsteadOfLocalDatabaseId() {
        User user = new User("local-sqlite-id", "luminous", "luminous@example.test",
                "Luminous", Role.STUDENT, "password-hash");

        assertEquals("firebase-uid", AquaPointsStore.resolveAccountUid(
                user, "firebase-uid", "LUMINOUS@example.test", false));
    }

    @Test
    public void accountRejectsAnonymousOrMismatchedFirebaseIdentity() {
        User user = new User("local-sqlite-id", "luminous", "luminous@example.test",
                "Luminous", Role.STUDENT, "password-hash");

        assertNull(AquaPointsStore.resolveAccountUid(
                user, "firebase-uid", "other@example.test", false));
        assertNull(AquaPointsStore.resolveAccountUid(
                user, "firebase-uid", "luminous@example.test", true));
    }
}
