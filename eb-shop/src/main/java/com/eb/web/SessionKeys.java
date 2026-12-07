package com.eb.web;

public final class SessionKeys {
    private SessionKeys() {}

    public static final String MEMBER_ID = "memberId";

    // in-progress checkout
    public static final String CHECKOUT_ITEM_IDS = "checkout.cartItemIds";
    public static final String CHECKOUT_COUPON = "checkout.couponCode";
    public static final String CHECKOUT_ADDRESS_ID = "checkout.addressId";
    public static final String CHECKOUT_PAYMENT = "checkout.paymentMethod";
}
