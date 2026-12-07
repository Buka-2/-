package com.eb.service;

/** Login was rejected; the message is shown to the user. */
public class AuthException extends RuntimeException {
    public AuthException(String message) {
        super(message);
    }
}
