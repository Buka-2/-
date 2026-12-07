package com.eb.entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** REQ5-1 rule 3 and REQ5-2 case 3. */
class CouponTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);

    private Coupon coupon(int discount, int minSpend, LocalDate validUntil) {
        return new Coupon(null, "SAVE50", "滿 500 折 50", discount, minSpend, validUntil);
    }

    @Test
    void usableCoupon() {
        assertNull(coupon(50, 500, TODAY).checkUsable(600, TODAY));
    }

    @Test
    void validOnItsLastDay_expiredTheDayAfter() {
        Coupon c = coupon(50, 500, TODAY);
        assertNull(c.checkUsable(600, TODAY));
        assertEquals("優惠券已過期", c.checkUsable(600, TODAY.plusDays(1)));
    }

    @Test
    void belowMinimumSpend() {
        assertEquals("未達最低消費 NT$3,000", coupon(200, 3_000, TODAY).checkUsable(2_999, TODAY));
    }

    @Test
    void usedCouponCannotBeUsedAgain() {
        Coupon c = coupon(50, 500, TODAY);
        c.markUsed(LocalDateTime.now());
        assertEquals("優惠券已使用", c.checkUsable(600, TODAY));
        assertThrows(IllegalStateException.class, () -> c.markUsed(LocalDateTime.now()));
    }

    @Test
    void discountNeverExceedsSubtotal() {
        assertEquals(50, coupon(50, 0, TODAY).discountFor(600));
        assertEquals(30, coupon(50, 0, TODAY).discountFor(30));
    }
}
