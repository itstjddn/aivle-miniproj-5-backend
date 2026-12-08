package com.aivle.bookapp.exception;

public class DuplicateUsernameException extends RuntimeException {

    public DuplicateUsernameException(String username) {
        super("Duplicate username: " + username);
    }
}