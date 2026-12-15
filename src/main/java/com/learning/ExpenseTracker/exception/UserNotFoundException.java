package com.learning.ExpenseTracker.exception;

/** The authenticated principal no longer exists in the database. Mapped to HTTP 401. */
public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(String message) {
        super(message);
    }
}
