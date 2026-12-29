package com.aquatriage.General_Module.shell;

import com.aquatriage.General_Module.model.Role;

import java.util.ArrayList;
import java.util.List;

/** The list of modules shown in the app. Register yours in CoreApp. */
public final class ModuleRegistry {
    private final List<AppModule> modules = new ArrayList<>();

    public void register(AppModule module) {
        for (AppModule m : modules) {
            if (m.id.equals(module.id)) {
                throw new IllegalArgumentException("A module with id '" + module.id + "' already exists.");
            }
        }
        modules.add(module);
    }

    /** Modules a user with the given role is allowed to open, in registration order. */
    public List<AppModule> visibleFor(Role role) {
        List<AppModule> result = new ArrayList<>();
        for (AppModule m : modules) {
            if (m.roles.contains(role)) {
                result.add(m);
            }
        }
        return result;
    }

    /** Prefer a requested start destination, then fall back to the first role-visible module. */
    public AppModule initialFor(Role role, String preferredId) {
        List<AppModule> visible = visibleFor(role);
        for (AppModule module : visible) {
            if (module.id.equals(preferredId)) {
                return module;
            }
        }
        if (visible.isEmpty()) {
            throw new IllegalStateException("No modules registered for role '" + role + "'.");
        }
        return visible.get(0);
    }
}
