package com.eb.service;

import com.eb.entity.*;
import com.eb.repository.*;
import com.eb.service.CheckoutException.Reason;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.annotation.DirtiesContext;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;

/**
 * REQ5-3 (all-or-nothing) and "no overselling" with real transactions.
 * <p>
 * Unlike OrderServiceTest these tests are NOT wrapped in a rolled-back test transaction,
 * because the point is what the database really contains after commit or rollback.
 * They change the data, so the Spring context (and its in-memory database) is thrown
 * away afterwards and the next test class starts again from fresh demo data.
 */
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class OrderServiceConcurrencyTest {

    @Autowired OrderService orderService;
    @Autowired CartService cartService;
    @Autowired MemberRepository memberRepository;
    @Autowired ProductRepository productRepository;
    @Autowired CartItemRepository cartItemRepository;
    @Autowired ShippingAddressRepository addressRepository;
    @Autowired CouponRepository couponRepository;
    @Autowired OrderRepository orderRepository;
    @Autowired NotificationRepository notificationRepository;
    @Autowired OrderSequenceRepository sequenceRepository;

    /** Spy: calls the real service, unless a test makes it fail. Reset after every test. */
    @SpyBean NotificationService notificationService;

    private Product product(String name) {
        return productRepository.findAll().stream()
                .filter(p -> p.getName().equals(name)).findFirst().orElseThrow();
    }

    /** A new buyer with an address and one cart item. */
    private Member newBuyerWithCartItem(String email, String productName, int quantity) {
        Member member = memberRepository.save(new Member(email, "x", "測試買家", null, "0900000000", 0));
        addressRepository.save(new ShippingAddress(member, "測試買家", "0900-000-000", "測試路1號", true));
        cartItemRepository.save(new CartItem(member, product(productName), quantity));
        return member;
    }

    private Callable<Object> placeCod(Member buyer, CyclicBarrier startTogether) {
        Long cartItemId = cartItemRepository.findByBuyerOrderByCartItemIdAsc(buyer).get(0).getCartItemId();
        Long addressId = addressRepository.findByMemberOrderByDefaultAddressDescAddressIdAsc(buyer).get(0).getAddressId();
        return () -> {
            startTogether.await(10, TimeUnit.SECONDS);
            try {
                return orderService.placeOrder(buyer.getMemberId(), List.of(cartItemId), addressId,
                        PaymentMethod.COD, null);
            } catch (Exception e) {
                return e;
            }
        };
    }

    private List<Object> runTogether(List<Member> buyers) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(buyers.size());
        try {
            CyclicBarrier barrier = new CyclicBarrier(buyers.size());
            List<Future<Object>> futures = new ArrayList<>();
            for (Member buyer : buyers) {
                futures.add(pool.submit(placeCod(buyer, barrier)));
            }
            List<Object> results = new ArrayList<>();
            for (Future<Object> f : futures) {
                results.add(f.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void twoBuyersRaceForTheLastItem_onlyOneOrderIsCreated() throws Exception {
        // 陶瓷馬克杯 has stock 1 in the demo data.
        Member first = newBuyerWithCartItem("race1@eb.com", "陶瓷馬克杯", 1);
        Member second = newBuyerWithCartItem("race2@eb.com", "陶瓷馬克杯", 1);
        long ordersBefore = orderRepository.count();

        List<Object> results = runTogether(List.of(first, second));

        long created = results.stream().filter(r -> r instanceof Order).count();
        List<Object> rejected = results.stream().filter(r -> !(r instanceof Order)).toList();
        assertEquals(1, created, "exactly one buyer gets the last item");
        assertEquals(1, rejected.size());
        assertInstanceOf(CheckoutException.class, rejected.get(0));
        assertEquals(Reason.OUT_OF_STOCK, ((CheckoutException) rejected.get(0)).getReason());
        assertEquals(0, product("陶瓷馬克杯").getStock(), "stock must not go negative");
        assertEquals(ordersBefore + 1, orderRepository.count());
    }

    @Test
    void ordersPlacedAtTheSameTime_getDifferentOrderNumbers() throws Exception {
        // Different products, so the buyers do not wait for each other's product locks.
        List<String> productNames = List.of("香氛蠟燭", "帆布托特包", "USB-C 充電線", "藍牙耳機", "不鏽鋼保溫杯");
        List<Member> buyers = new ArrayList<>();
        for (int i = 0; i < productNames.size(); i++) {
            buyers.add(newBuyerWithCartItem("number" + i + "@eb.com", productNames.get(i), 1));
        }

        List<Object> results = runTogether(buyers);

        Set<String> numbers = new HashSet<>();
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        for (Object r : results) {
            assertInstanceOf(Order.class, r, () -> "every order should succeed, got: " + r);
            String number = ((Order) r).getOrderNumber();
            assertTrue(number.matches("EB" + today + "\\d{4}"), number);
            numbers.add(number);
        }
        assertEquals(buyers.size(), numbers.size(), "order numbers must be unique: " + numbers);
    }

    @Test
    void sameCartItemSubmittedTwiceAtTheSameTime_createsOnlyOneOrder() throws Exception {
        // A double click on "下訂單": two requests for the very same cart item and wallet.
        Member buyer = newBuyerWithCartItem("double@eb.com", "USB-C 充電線", 1);
        buyer = memberRepository.findById(buyer.getMemberId()).orElseThrow();
        Long buyerId = buyer.getMemberId();
        Long cartItemId = cartItemRepository.findByBuyerOrderByCartItemIdAsc(buyer).get(0).getCartItemId();
        Long addressId = addressRepository.findByMemberOrderByDefaultAddressDescAddressIdAsc(buyer).get(0).getAddressId();
        int stockBefore = product("USB-C 充電線").getStock();
        long ordersBefore = orderRepository.count();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CyclicBarrier barrier = new CyclicBarrier(2);
        List<Future<Object>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                try {
                    return orderService.placeOrder(buyerId, List.of(cartItemId), addressId, PaymentMethod.COD, null);
                } catch (Exception e) {
                    return e;
                }
            }));
        }
        long created = 0;
        for (Future<Object> f : futures) {
            if (f.get(30, TimeUnit.SECONDS) instanceof Order) created++;
        }
        pool.shutdownNow();

        assertEquals(1, created, "one click, one order");
        assertEquals(ordersBefore + 1, orderRepository.count());
        assertEquals(stockBefore - 1, product("USB-C 充電線").getStock(), "stock deducted once");
    }

    @Test
    void doubleClickOnAddToCart_raisesTheQuantityInsteadOfCreatingTwoRows() throws Exception {
        Member buyer = memberRepository.save(new Member("clicker@eb.com", "x", "測試買家", null, "0900000000", 0));
        Long productId = product("USB-C 充電線").getProductId();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CyclicBarrier barrier = new CyclicBarrier(2);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                cartService.addToCart(buyer.getMemberId(), productId);
                return null;
            }));
        }
        for (Future<?> f : futures) f.get(30, TimeUnit.SECONDS);
        pool.shutdownNow();

        List<CartItem> rows = cartItemRepository.findByBuyerOrderByCartItemIdAsc(buyer);
        assertEquals(1, rows.size(), "one cart row per product");
        assertEquals(2, rows.get(0).getQuantity());
    }

    @Test
    void duplicateCartRowsOfTheLastItem_areRejectedAsOutOfStock() {
        // Two cart rows for the same product (e.g. added by a double click) must be checked together.
        Member seller = memberRepository.findByEmail("seller.life@eb.com").orElseThrow();
        Product lastOne = productRepository.save(
                new Product(seller, "最後一件測試品", "測試", 100, 1, ProductStatus.LISTED, "🎁"));
        Member buyer = memberRepository.save(new Member("dup@eb.com", "x", "測試買家", null, "0900000000", 0));
        addressRepository.save(new ShippingAddress(buyer, "測試買家", "0900-000-000", "測試路1號", true));
        Long first = cartItemRepository.save(new CartItem(buyer, lastOne, 1)).getCartItemId();
        Long second = cartItemRepository.save(new CartItem(buyer, lastOne, 1)).getCartItemId();
        Long addressId = addressRepository.findByMemberOrderByDefaultAddressDescAddressIdAsc(buyer).get(0).getAddressId();

        CheckoutException e = assertThrows(CheckoutException.class, () ->
                orderService.placeOrder(buyer.getMemberId(), List.of(first, second), addressId, PaymentMethod.COD, null));

        assertEquals(Reason.OUT_OF_STOCK, e.getReason());
        assertEquals(1, productRepository.findById(lastOne.getProductId()).orElseThrow().getStock());
    }

    @Test
    void failureAfterTheOrderWasCreated_undoesEverything() {
        Member buyer = memberRepository.findByEmail("buyer@eb.com").orElseThrow();
        Long buyerId = buyer.getMemberId();
        Long itemId = cartItemRepository.findByBuyerOrderByCartItemIdAsc(buyer).stream()
                .filter(i -> i.getProduct().getName().equals("不鏽鋼保溫杯"))
                .findFirst().orElseThrow().getCartItemId();
        Long addressId = addressRepository.findByMemberOrderByDefaultAddressDescAddressIdAsc(buyer).get(0).getAddressId();
        cartService.updateQuantity(buyerId, itemId, 2);          // 2 x 480 = 960, enough for the SAVE50 coupon

        int stockBefore = product("不鏽鋼保溫杯").getStock();
        int walletBefore = memberRepository.findById(buyerId).orElseThrow().getWalletBalance();
        long ordersBefore = orderRepository.count();
        long noticesBefore = notificationRepository.count();
        String day = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        int sequenceBefore = sequenceRepository.findById(day).map(OrderSequence::getLastSeq).orElse(0);

        // The last step of placeOrder (the notification) fails, after stock, order, wallet and coupon were changed.
        doThrow(new IllegalStateException("simulated failure")).when(notificationService)
                .notify(any(Member.class), anyString());

        assertThrows(IllegalStateException.class, () ->
                orderService.placeOrder(buyerId, List.of(itemId), addressId, PaymentMethod.EB_WALLET, "SAVE50"));

        assertEquals(stockBefore, product("不鏽鋼保溫杯").getStock(), "stock restored");
        assertEquals(walletBefore, memberRepository.findById(buyerId).orElseThrow().getWalletBalance(), "wallet restored");
        assertFalse(couponRepository.findByOwnerAndCodeIgnoreCase(buyer, "SAVE50").orElseThrow().isUsed(), "coupon still unused");
        assertTrue(cartItemRepository.existsById(itemId), "cart item still there");
        assertEquals(ordersBefore, orderRepository.count(), "no order saved");
        assertEquals(noticesBefore, notificationRepository.count(), "no notification saved");
        assertEquals(sequenceBefore, sequenceRepository.findById(day).map(OrderSequence::getLastSeq).orElse(0),
                "order number is not used up");
    }
}
