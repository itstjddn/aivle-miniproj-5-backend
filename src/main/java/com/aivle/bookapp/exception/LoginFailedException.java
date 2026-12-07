package com.aivle.bookapp.exception;

public class LoginFailedException extends RuntimeException {

    public LoginFailedException() {
        super("Invalid username or password");
    }

    public LoginFailedException(String message) {
        super(message);
    }
}