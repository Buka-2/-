package com.eb.entity;

/**
 * Amount breakdown of an order, calculated by the rules in REQ5-1.
 * All amounts are integer NT$.
 */
public record OrderAmount(int subtotal, int discount, int shippingFee, int total) {

    /** Shipping fee per order. */
    public static final int SHIPPING_FEE = 60;
    /** Subtotal (before discount) at or above this amount ships free. */
    public static final int FREE_SHIPPING_THRESHOLD = 499;
    /** Cash on delivery is not allowed above this total (REQ5-2 case 5). */
    public static final int COD_LIMIT = 20_000;

    /**
     * @param subtotal       Σ(unit price × quantity)
     * @param couponDiscount discount from the coupon, already capped at the subtotal; 0 when no coupon
     */
    public static OrderAmount calculate(int subtotal, int couponDiscount) {
        if (subtotal < 0 || couponDiscount < 0) {
            throw new IllegalArgumentException("amounts must not be negative");
        }
        int discount = Math.min(couponDiscount, subtotal);
        // Free-shipping threshold uses the subtotal BEFORE discount.
        int shippingFee = subtotal >= FREE_SHIPPING_THRESHOLD ? 0 : SHIPPING_FEE;
        int total = subtotal - discount + shippingFee;
        return new OrderAmount(subtotal, discount, shippingFee, total);
    }

    public boolean allowsCashOnDelivery() {
        return total <= COD_LIMIT;
    }
}
