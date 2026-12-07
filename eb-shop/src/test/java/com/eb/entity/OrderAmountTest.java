package com.eb.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** REQ5-1 amount rules, using the acceptance-criteria examples of US-04. */
class OrderAmountTest {

    @Test
    void subtotal480_paysShippingFee() {
        OrderAmount a = OrderAmount.calculate(480, 0);
        assertEquals(60, a.shippingFee());
        assertEquals(540, a.total());
    }

    @Test
    void subtotal499_shipsFree() {
        OrderAmount a = OrderAmount.calculate(499, 0);
        assertEquals(0, a.shippingFee());
        assertEquals(499, a.total());
    }

    @Test
    void subtotal600_withCoupon50_freeShippingUsesSubtotalBeforeDiscount() {
        OrderAmount a = OrderAmount.calculate(600, 50);
        assertEquals(50, a.discount());
        assertEquals(0, a.shippingFee());
        assertEquals(550, a.total());
    }

    @Test
    void discountIsCappedAtSubtotal() {
        OrderAmount a = OrderAmount.calculate(100, 300);
        assertEquals(100, a.discount());
        assertEquals(60, a.total());
    }

    @Test
    void cashOnDeliveryLimitIs20000() {
        assertTrue(OrderAmount.calculate(20_000, 0).allowsCashOnDelivery());
        assertFalse(OrderAmount.calculate(20_001, 0).allowsCashOnDelivery());
    }

    @Test
    void negativeAmountsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> OrderAmount.calculate(-1, 0));
    }
}
