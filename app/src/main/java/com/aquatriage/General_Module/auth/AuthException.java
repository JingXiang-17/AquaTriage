package com.aquatriage.General_Module.auth;

/** Thrown for any user-facing auth problem. The message is safe to show in the UI. */
public class AuthException extends Exception {
    public AuthException(String message) {
        super(message);
    }
}
