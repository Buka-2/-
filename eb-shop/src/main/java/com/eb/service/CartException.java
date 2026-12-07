package com.eb.service;

/** A shopping-cart operation was rejected; the message is shown to the user. */
public class CartException extends RuntimeException {
    public CartException(String message) {
        super(message);
    }
}
