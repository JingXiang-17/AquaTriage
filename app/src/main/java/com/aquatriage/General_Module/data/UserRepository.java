package com.aquatriage.General_Module.data;

import com.aquatriage.General_Module.model.User;

import java.util.List;

/**
 * Storage abstraction for users. The app uses the SQLite implementation
 * (storage/SqliteUserRepository). To use Firebase / a REST backend later,
 * write another implementation of this interface and pass it to AuthService in CoreApp.
 * Methods that look up a single user return null when nothing matches.
 */
public interface UserRepository {
    List<User> findAll();

    User findById(String id);

    User findByUsername(String username);

    User findByEmail(String email);

    /** Index-backed existence probes: cheaper than loading a full User row. */
    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    /** Inserts the user, or updates it if a user with the same id already exists. */
    void save(User user);
}
