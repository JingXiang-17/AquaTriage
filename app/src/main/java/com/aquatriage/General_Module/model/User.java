package com.aquatriage.General_Module.model;

import java.util.Objects;
import java.util.UUID;

/** Common User model shared by every module. */
public class User {
    private final String id;
    private final String username;
    private String email;
    private String fullName;
    private Role role;
    private String passwordHash;

    public User(String id, String username, String email, String fullName, Role role, String passwordHash) {
        this.id = Objects.requireNonNull(id);
        this.username = Objects.requireNonNull(username);
        this.email = Objects.requireNonNull(email);
        this.fullName = Objects.requireNonNull(fullName);
        this.role = Objects.requireNonNull(role);
        this.passwordHash = Objects.requireNonNull(passwordHash);
    }

    public static User create(String username, String email, String fullName, Role role, String passwordHash) {
        return new User(UUID.randomUUID().toString(), username, email, fullName, role, passwordHash);
    }

    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public String getFullName() { return fullName; }
    public Role getRole() { return role; }
    public String getPasswordHash() { return passwordHash; }

    public void setEmail(String email) { this.email = Objects.requireNonNull(email); }
    public void setFullName(String fullName) { this.fullName = Objects.requireNonNull(fullName); }
    public void setRole(Role role) { this.role = Objects.requireNonNull(role); }
    public void setPasswordHash(String passwordHash) { this.passwordHash = Objects.requireNonNull(passwordHash); }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof User && ((User) o).id.equals(id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return username + " (" + role + ")";
    }
}
