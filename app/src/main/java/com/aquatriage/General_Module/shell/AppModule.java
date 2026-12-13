package com.aquatriage.General_Module.shell;

import androidx.annotation.DrawableRes;
import androidx.fragment.app.Fragment;

import com.aquatriage.General_Module.model.Role;

import java.util.function.Supplier;

/** A feature that plugs into the app shell (bottom navigation + home screen). */
public final class AppModule {
    public final String id;
    public final String title;
    public final String description;
    @DrawableRes
    public final int iconRes;
    public final Role minRole;
    public final Supplier<Fragment> factory;

    public AppModule(String id, String title, String description, @DrawableRes int iconRes,
                     Role minRole, Supplier<Fragment> factory) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.iconRes = iconRes;
        this.minRole = minRole;
        this.factory = factory;
    }
}
