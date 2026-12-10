package com.eb.service;

/**
 * Thrown when an order cannot be placed (REQ5-2). When it is thrown inside
 * {@link OrderService#placeOrder}, the whole transaction is rolled back, so stock,
 * wallet balance and coupon stay unchanged (REQ5-3).
 */
public class CheckoutException extends RuntimeException {

    public enum Reason {
        EMPTY_SELECTION,
        MIXED_SELLERS,
        OWN_PRODUCT,
        PRODUCT_DELISTED,
        OUT_OF_STOCK,
        COUPON_INVALID,
        INSUFFICIENT_BALANCE,
        COD_LIMIT_EXCEEDED,
        NO_ADDRESS,
        NO_PAYMENT_METHOD,
        /** The total differs from the one shown on the checkout page (cart changed meanwhile). */
        AMOUNT_CHANGED
    }

    private final Reason reason;
    /** Cart item that caused the problem, when there is one. */
    private final Long cartItemId;

    public CheckoutException(Reason reason, String message) {
        this(reason, message, null);
    }

    public CheckoutException(Reason reason, String message, Long cartItemId) {
        super(message);
        this.reason = reason;
        this.cartItemId = cartItemId;
    }

    public Reason getReason() { return reason; }
    public Long getCartItemId() { return cartItemId; }
}
