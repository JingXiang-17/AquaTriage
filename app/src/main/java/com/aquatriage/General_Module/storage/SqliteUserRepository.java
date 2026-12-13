package com.aquatriage.General_Module.storage;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.aquatriage.General_Module.data.UserRepository;
import com.aquatriage.General_Module.model.Role;
import com.aquatriage.General_Module.model.User;

import java.util.ArrayList;
import java.util.List;

/** Stores users in the phone's built-in SQLite database. */
public class SqliteUserRepository extends SQLiteOpenHelper implements UserRepository {
    private static final String DB_NAME = "core_module.db";
    private static final int DB_VERSION = 1;

    private static final String TABLE = "users";
    private static final String COL_ID = "id";
    private static final String COL_USERNAME = "username";
    private static final String COL_EMAIL = "email";
    private static final String COL_FULL_NAME = "full_name";
    private static final String COL_ROLE = "role";
    private static final String COL_PASSWORD_HASH = "password_hash";

    public SqliteUserRepository(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + COL_ID + " TEXT PRIMARY KEY, "
                + COL_USERNAME + " TEXT NOT NULL UNIQUE COLLATE NOCASE, "
                + COL_EMAIL + " TEXT NOT NULL UNIQUE COLLATE NOCASE, "
                + COL_FULL_NAME + " TEXT NOT NULL, "
                + COL_ROLE + " TEXT NOT NULL, "
                + COL_PASSWORD_HASH + " TEXT NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // No schema changes yet. When you change the table, raise DB_VERSION and migrate here.
    }

    @Override
    public List<User> findAll() {
        List<User> result = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query(TABLE, null, null, null, null, null, COL_USERNAME + " COLLATE NOCASE")) {
            while (c.moveToNext()) {
                result.add(fromCursor(c));
            }
        }
        return result;
    }

    @Override
    public User findById(String id) {
        return findOne(COL_ID + " = ?", id);
    }

    @Override
    public User findByUsername(String username) {
        return findOne(COL_USERNAME + " = ?", username);
    }

    @Override
    public User findByEmail(String email) {
        return findOne(COL_EMAIL + " = ?", email);
    }

    @Override
    public void save(User user) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_USERNAME, user.getUsername());
        values.put(COL_EMAIL, user.getEmail());
        values.put(COL_FULL_NAME, user.getFullName());
        values.put(COL_ROLE, user.getRole().name());
        values.put(COL_PASSWORD_HASH, user.getPasswordHash());

        int updated = db.update(TABLE, values, COL_ID + " = ?", new String[]{user.getId()});
        if (updated == 0) {
            values.put(COL_ID, user.getId());
            db.insertOrThrow(TABLE, null, values);
        }
    }

    private User findOne(String where, String arg) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query(TABLE, null, where, new String[]{arg}, null, null, null, "1")) {
            return c.moveToFirst() ? fromCursor(c) : null;
        }
    }

    private static User fromCursor(Cursor c) {
        return new User(
                c.getString(c.getColumnIndexOrThrow(COL_ID)),
                c.getString(c.getColumnIndexOrThrow(COL_USERNAME)),
                c.getString(c.getColumnIndexOrThrow(COL_EMAIL)),
                c.getString(c.getColumnIndexOrThrow(COL_FULL_NAME)),
                Role.valueOf(c.getString(c.getColumnIndexOrThrow(COL_ROLE))),
                c.getString(c.getColumnIndexOrThrow(COL_PASSWORD_HASH)));
    }
}
