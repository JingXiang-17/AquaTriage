package com.aquatriage.General_Module.shell;

import androidx.annotation.DrawableRes;
import androidx.fragment.app.Fragment;

import com.aquatriage.General_Module.model.Role;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Supplier;

/** A feature that plugs into the app shell (bottom navigation + home screen). */
public final class AppModule {
    public final String id;
    public final String title;
    public final String description;
    @DrawableRes
    public final int iconRes;
    public final Set<Role> roles;
    public final Supplier<Fragment> factory;

    /** Visible to every role (home, profile, student modules). */
    public AppModule(String id, String title, String description, @DrawableRes int iconRes,
                     Role role, Supplier<Fragment> factory) {
        this(id, title, description, iconRes, Collections.singleton(role), factory);
    }

    /** Explicit per-role visibility: only roles in the set see this module. */
    public AppModule(String id, String title, String description, @DrawableRes int iconRes,
                     Set<Role> roles, Supplier<Fragment> factory) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.iconRes = iconRes;
        this.roles = Collections.unmodifiableSet(EnumSet.copyOf(roles));
        this.factory = factory;
    }
}
