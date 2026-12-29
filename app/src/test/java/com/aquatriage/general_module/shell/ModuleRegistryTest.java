package com.aquatriage.General_Module.shell;

import com.aquatriage.General_Module.model.Role;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ModuleRegistryTest {

    @Test
    public void initialForPrefersHomeWhenVisible() {
        ModuleRegistry registry = new ModuleRegistry();
        registry.register(module("queue", Role.ADMIN));
        registry.register(module("home", Role.STUDENT));

        assertEquals("home", registry.initialFor(Role.STUDENT, "home").id);
    }

    @Test
    public void initialForFallsBackToFirstVisibleModule() {
        ModuleRegistry registry = new ModuleRegistry();
        registry.register(module("queue", Role.ADMIN));
        registry.register(module("map", Role.ADMIN));

        assertEquals("queue", registry.initialFor(Role.ADMIN, "home").id);
    }

    @Test(expected = IllegalStateException.class)
    public void initialForFailsWhenRoleHasNoVisibleModules() {
        new ModuleRegistry().initialFor(Role.ADMIN, "home");
    }

    private static AppModule module(String id, Role role) {
        return new AppModule(id, id, "", 0, role, () -> null);
    }
}
