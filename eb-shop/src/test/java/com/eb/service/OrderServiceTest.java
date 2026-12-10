package com.eb.service;

import com.eb.entity.*;
import com.eb.repository.*;
import com.eb.service.CheckoutException.Reason;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Place Order against the seeded demo data (in-memory H2, see src/test/resources).
 * Each test runs in a transaction that is rolled back afterwards.
 */
@SpringBootTest
@Transactional
class OrderServiceTest {

    @Autowired OrderService orderService;
    @Autowired CartService cartService;
    @Autowired MemberRepository memberRepository;
    @Autowired ProductRepository productRepository;
    @Autowired CartItemRepository cartItemRepository;
    @Autowired ShippingAddressRepository addressRepository;
    @Autowired CouponRepository couponRepository;
    @Autowired OrderRepository orderRepository;
    @Autowired NotificationRepository notificationRepository;

    private Member buyer() {
        return memberRepository.findByEmail("buyer@eb.com").orElseThrow();
    }

    private Long cartItemId(Member buyer, String productName) {
        return cartItemRepository.findByBuyerOrderByCartItemIdAsc(buyer).stream()
                .filter(i -> i.getProduct().getName().equals(productName))
                .findFirst().orElseThrow().getCartItemId();
    }

    private Product product(String name) {
        return productRepository.findAll().stream()
                .filter(p -> p.getName().equals(name)).findFirst().orElseThrow();
    }

    private Long defaultAddressId(Member buyer) {
        return addressRepository.findByMemberOrderByDefaultAddressDescAddressIdAsc(buyer).get(0).getAddressId();
    }

    @Test
    void placeOrder_walletPayment_happyPath() {
        Member buyer = buyer();
        Long itemId = cartItemId(buyer, "不鏽鋼保溫杯");

        Order order = orderService.placeOrder(buyer.getMemberId(), List.of(itemId),
                defaultAddressId(buyer), PaymentMethod.EB_WALLET, null);

        assertTrue(order.getOrderNumber().matches("EB\\d{8}\\d{4}"));
        assertEquals(OrderStatus.TO_SHIP, order.getStatus());
        assertEquals(480, order.getSubtotal());
        assertEquals(60, order.getShippingFee());
        assertEquals(540, order.getTotalAmount());
        assertEquals(9, product("不鏽鋼保溫杯").getStock());
        assertEquals(460, buyer().getWalletBalance());
        assertFalse(cartItemRepository.existsById(itemId));
        // other cart items stay
        assertTrue(cartItemRepository.findByBuyerOrderByCartItemIdAsc(buyer).size() > 0);
        var buyerNotices = notificationRepository.findByRecipientOrderByCreatedAtDescNotificationIdDesc(buyer);
        var sellerNotices = notificationRepository.findByRecipientOrderByCreatedAtDescNotificationIdDesc(order.getSeller());
        assertEquals(1, buyerNotices.size());
        assertEquals(1, sellerNotices.size());
        // each notification carries the order number (acceptance criteria, happy path)
        assertTrue(buyerNotices.get(0).getMessage().contains(order.getOrderNumber()));
        assertTrue(sellerNotices.get(0).getMessage().contains(order.getOrderNumber()));
    }

    @Test
    void cartChangedInAnotherTab_totalDiffers_nothingChanges() {
        Member buyer = buyer();
        Long itemId = cartItemId(buyer, "不鏽鋼保溫杯");
        Long addressId = defaultAddressId(buyer);
        int seen = orderService.previewCheckout(buyer.getMemberId(), List.of(itemId), null).amount().total();
        assertEquals(540, seen);

        // another tab raises the quantity to 2 before 下訂單 is pressed
        cartService.updateQuantities(buyer.getMemberId(), Map.of(itemId, 2));

        CheckoutException e = assertThrows(CheckoutException.class, () ->
                orderService.placeOrder(buyer.getMemberId(), List.of(itemId), addressId,
                        PaymentMethod.EB_WALLET, null, seen));
        assertEquals(Reason.AMOUNT_CHANGED, e.getReason());
        assertTrue(e.getMessage().contains("NT$540") && e.getMessage().contains("NT$960"));
        assertEquals(1000, buyer().getWalletBalance());
        assertEquals(10, product("不鏽鋼保溫杯").getStock());
        assertTrue(cartItemRepository.existsById(itemId));
        assertEquals(0, orderRepository.count());

        // after seeing the new amount, the buyer can place the order
        Order order = orderService.placeOrder(buyer.getMemberId(), List.of(itemId), addressId,
                PaymentMethod.EB_WALLET, null, 960);
        assertEquals(960, order.getTotalAmount());
        assertEquals(40, buyer().getWalletBalance());
    }

    @Test
    void placeOrder_withCoupon_subtotal600_pays550() {
        Member buyer = buyer();
        Long toteId = cartItemId(buyer, "帆布托特包");
        cartService.updateQuantity(buyer.getMemberId(), toteId, 2);

        Order order = orderService.placeOrder(buyer.getMemberId(), List.of(toteId),
                defaultAddressId(buyer), PaymentMethod.EB_WALLET, "save50");

        assertEquals(600, order.getSubtotal());
        assertEquals(50, order.getDiscount());
        assertEquals(0, order.getShippingFee());
        assertEquals(550, order.getTotalAmount());
        assertTrue(couponRepository.findByOwnerAndCodeIgnoreCase(buyer, "SAVE50").orElseThrow().isUsed());
    }

    @Test
    void updateQuantities_savesChangedQuantity_andSkipsUnchangedOne() {
        Member buyer = buyer();
        Long toteId = cartItemId(buyer, "帆布托特包");
        // 陶瓷馬克杯: cart quantity 2 but only 1 in stock. Unchanged, so it is not checked here;
        // checkout reports it instead (REQ5-2 case 1).
        Long mugId = cartItemId(buyer, "陶瓷馬克杯");

        cartService.updateQuantities(buyer.getMemberId(), Map.of(toteId, 2, mugId, 2));

        assertEquals(2, cartItemRepository.findById(toteId).orElseThrow().getQuantity());
        assertEquals(2, cartItemRepository.findById(mugId).orElseThrow().getQuantity());
    }

    @Test
    void updateQuantities_rejectsQuantityAboveStock() {
        Member buyer = buyer();
        Long toteId = cartItemId(buyer, "帆布托特包");
        int stock = product("帆布托特包").getStock();

        assertThrows(CartException.class,
                () -> cartService.updateQuantities(buyer.getMemberId(), Map.of(toteId, stock + 1)));
    }

    @Test
    void previewCheckout_subtotal499_shipsFree() {
        Member buyer = buyer();
        CheckoutPreview preview = orderService.previewCheckout(buyer.getMemberId(),
                List.of(cartItemId(buyer, "香氛蠟燭"), cartItemId(buyer, "帆布托特包")), null);
        assertEquals(499, preview.amount().subtotal());
        assertEquals(0, preview.amount().shippingFee());
        assertEquals(499, preview.amount().total());
        assertEquals(2, preview.addresses().size());
    }

    @Test
    void previewCheckout_removesDelistedItem() {
        Member buyer = buyer();
        Long soapId = cartItemId(buyer, "手工皂禮盒");
        CheckoutPreview preview = orderService.previewCheckout(buyer.getMemberId(),
                List.of(cartItemId(buyer, "不鏽鋼保溫杯"), soapId), null);
        assertEquals(1, preview.items().size());
        assertEquals(List.of(soapId), preview.removedCartItemIds());
    }

    @Test
    void outOfStock_nothingChanges() {
        Member buyer = buyer();
        CheckoutException e = assertThrows(CheckoutException.class, () ->
                orderService.placeOrder(buyer.getMemberId(), List.of(cartItemId(buyer, "陶瓷馬克杯")),
                        defaultAddressId(buyer), PaymentMethod.EB_WALLET, null));
        assertEquals(Reason.OUT_OF_STOCK, e.getReason());
        assertEquals("陶瓷馬克杯 庫存不足，目前剩餘 1 件", e.getMessage());
        assertEquals(1, product("陶瓷馬克杯").getStock());
        assertEquals(1_000, buyer().getWalletBalance());
        assertEquals(0, orderRepository.count());
    }

    @Test
    void delistedProduct_isRejected() {
        Member buyer = buyer();
        Long soapId = cartItemId(buyer, "手工皂禮盒");
        CheckoutException e = assertThrows(CheckoutException.class, () ->
                orderService.placeOrder(buyer.getMemberId(), List.of(soapId),
                        defaultAddressId(buyer), PaymentMethod.COD, null));
        assertEquals(Reason.PRODUCT_DELISTED, e.getReason());
        assertEquals(soapId, e.getCartItemId());
    }

    @Test
    void insufficientWallet_rejected_butCashOnDeliveryWorks() {
        Member buyer = buyer();
        Long earbudsId = cartItemId(buyer, "藍牙耳機");
        CheckoutException e = assertThrows(CheckoutException.class, () ->
                orderService.placeOrder(buyer.getMemberId(), List.of(earbudsId),
                        defaultAddressId(buyer), PaymentMethod.EB_WALLET, null));
        assertEquals(Reason.INSUFFICIENT_BALANCE, e.getReason());
        assertEquals("錢包餘額不足（目前餘額 NT$1,000）", e.getMessage());
        assertEquals(8, product("藍牙耳機").getStock());
    }

    @Test
    void cashOnDelivery_wallet_unchanged() {
        Member buyer = buyer();
        Order order = orderService.placeOrder(buyer.getMemberId(), List.of(cartItemId(buyer, "藍牙耳機")),
                defaultAddressId(buyer), PaymentMethod.COD, null);
        assertEquals(1_280, order.getTotalAmount());
        assertEquals(1_000, buyer().getWalletBalance());
        assertEquals(7, product("藍牙耳機").getStock());
    }

    @Test
    void cashOnDelivery_over20000_rejected() {
        Member buyer = buyer();
        CheckoutException e = assertThrows(CheckoutException.class, () ->
                orderService.placeOrder(buyer.getMemberId(), List.of(cartItemId(buyer, "輕薄筆電")),
                        defaultAddressId(buyer), PaymentMethod.COD, null));
        assertEquals(Reason.COD_LIMIT_EXCEEDED, e.getReason());
    }

    @Test
    void mixedSellers_rejected() {
        Member buyer = buyer();
        CheckoutException e = assertThrows(CheckoutException.class, () ->
                orderService.validateSelection(buyer.getMemberId(),
                        List.of(cartItemId(buyer, "不鏽鋼保溫杯"), cartItemId(buyer, "藍牙耳機"))));
        assertEquals(Reason.MIXED_SELLERS, e.getReason());
        assertEquals("請一次結帳同一賣家的商品", e.getMessage());
    }

    @Test
    void invalidCoupons_showReason_andNothingChanges() {
        Member buyer = buyer();
        Long bottleId = cartItemId(buyer, "不鏽鋼保溫杯");
        Long addressId = defaultAddressId(buyer);
        String[][] cases = {
                {"NOPE", "優惠券不存在"},
                {"OLD100", "優惠券已過期"},
                {"USED30", "優惠券已使用"},
                {"BIG200", "未達最低消費 NT$3,000"},
        };
        for (String[] c : cases) {
            CheckoutException e = assertThrows(CheckoutException.class, () ->
                    orderService.placeOrder(buyer.getMemberId(), List.of(bottleId), addressId,
                            PaymentMethod.EB_WALLET, c[0]));
            assertEquals(Reason.COUPON_INVALID, e.getReason());
            assertEquals(c[1], e.getMessage());
        }
        assertEquals(10, product("不鏽鋼保溫杯").getStock());
        assertEquals(1_000, buyer().getWalletBalance());
    }

    @Test
    void invalidCoupon_inPreview_isNotApplied() {
        Member buyer = buyer();
        CheckoutPreview preview = orderService.previewCheckout(buyer.getMemberId(),
                List.of(cartItemId(buyer, "不鏽鋼保溫杯")), "OLD100");
        assertNull(preview.appliedCoupon());
        assertEquals("優惠券已過期", preview.couponError());
        assertEquals(540, preview.amount().total());
    }

    @Test
    void noAddress_rejected() {
        Member noAddress = memberRepository.findByEmail("noaddr@eb.com").orElseThrow();
        Long toteId = cartItemId(noAddress, "帆布托特包");
        CheckoutPreview preview = orderService.previewCheckout(noAddress.getMemberId(), List.of(toteId), null);
        assertFalse(preview.hasAddress());

        CheckoutException e = assertThrows(CheckoutException.class, () ->
                orderService.placeOrder(noAddress.getMemberId(), List.of(toteId), null, PaymentMethod.EB_WALLET, null));
        assertEquals(Reason.NO_ADDRESS, e.getReason());
    }

    @Test
    void otherBuyersCartItem_isIgnored() {
        Member noAddress = memberRepository.findByEmail("noaddr@eb.com").orElseThrow();
        Member buyer = buyer();
        CheckoutException e = assertThrows(CheckoutException.class, () ->
                orderService.validateSelection(buyer.getMemberId(), List.of(cartItemId(noAddress, "帆布托特包"))));
        assertEquals(Reason.EMPTY_SELECTION, e.getReason());
    }
}
