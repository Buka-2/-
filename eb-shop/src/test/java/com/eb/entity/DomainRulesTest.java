package com.eb.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Product stock, wallet payment and Order state transitions. */
class DomainRulesTest {

    @Test
    void deductStock() {
        Product p = new Product(null, "保溫杯", "生活用品", 480, 2, ProductStatus.LISTED, "🥤");
        p.deductStock(2);
        assertEquals(0, p.getStock());
        assertThrows(IllegalStateException.class, () -> p.deductStock(1));
    }

    @Test
    void delistedProductCannotBeSold() {
        Product p = new Product(null, "手工皂", "生活用品", 260, 5, ProductStatus.DELISTED, "🧼");
        assertThrows(IllegalStateException.class, () -> p.deductStock(1));
        assertEquals(5, p.getStock());
    }

    @Test
    void walletPayment() {
        Member m = new Member("a@b.c", "x", "王小明", null, null, 1_000);
        m.payFromWallet(540);
        assertEquals(460, m.getWalletBalance());
        assertThrows(IllegalStateException.class, () -> m.payFromWallet(461));
        assertEquals(460, m.getWalletBalance());
    }

    private Order newOrder() {
        Member buyer = new Member("b@eb.com", "x", "王小明", null, null, 0);
        Member seller = new Member("s@eb.com", "x", "林美玲", "好日子生活館", null, 0);
        ShippingAddress address = new ShippingAddress(buyer, "王小明", "0912-345-678", "桃園市中壢區中大路300號", true);
        return new Order("EB202612070001", buyer, seller, address, PaymentMethod.EB_WALLET,
                OrderAmount.calculate(480, 0), null, java.time.LocalDateTime.now());
    }

    @Test
    void newOrderIsToShip() {
        assertEquals(OrderStatus.TO_SHIP, newOrder().getStatus());
    }

    @Test
    void normalLifecycle() {
        Order o = newOrder();
        o.ship("TW1234567890");
        assertEquals(OrderStatus.SHIPPED, o.getStatus());
        o.confirmReceipt();
        assertEquals(OrderStatus.COMPLETED, o.getStatus());
    }

    @Test
    void cancelOnlyBeforeShipping() {
        Order o = newOrder();
        o.cancel();
        assertEquals(OrderStatus.CANCELLED, o.getStatus());

        Order shipped = newOrder();
        shipped.ship("TW1234567890");
        assertThrows(IllegalStateException.class, shipped::cancel);
    }

    @Test
    void cannotConfirmBeforeShipping() {
        assertThrows(IllegalStateException.class, () -> newOrder().confirmReceipt());
    }
}
