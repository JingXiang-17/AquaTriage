package com.aquatriage.General_Module.model;

/** User roles. Order matters: a higher ordinal means more privileges. */
public enum Role {
    STUDENT("Student"),
    STAFF("Staff"),
    ADMIN("Admin");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** True if this role has at least the privileges of {@code required}. */
    public boolean atLeast(Role required) {
        return this.ordinal() >= required.ordinal();
    }

    @Override
    public String toString() {
        return label;
    }
}
