package com.eb.service;

import com.eb.entity.*;
import com.eb.repository.*;
import com.eb.service.CheckoutException.Reason;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Core use case UC-01 Place Order (REQ5).
 */
@Service
public class OrderService {

    private final MemberRepository memberRepository;
    private final CartItemRepository cartItemRepository;
    private final ShippingAddressRepository addressRepository;
    private final CouponRepository couponRepository;
    private final OrderRepository orderRepository;
    private final NotificationService notificationService;
    private final OrderNumberGenerator orderNumberGenerator;

    @PersistenceContext
    private EntityManager entityManager;

    public OrderService(MemberRepository memberRepository, CartItemRepository cartItemRepository,
                        ShippingAddressRepository addressRepository, CouponRepository couponRepository,
                        OrderRepository orderRepository, NotificationService notificationService,
                        OrderNumberGenerator orderNumberGenerator) {
        this.memberRepository = memberRepository;
        this.cartItemRepository = cartItemRepository;
        this.addressRepository = addressRepository;
        this.couponRepository = couponRepository;
        this.orderRepository = orderRepository;
        this.notificationService = notificationService;
        this.orderNumberGenerator = orderNumberGenerator;
    }

    /**
     * Step "去結帳": the selected cart items must exist and come from one seller.
     */
    @Transactional(readOnly = true)
    public List<CartItem> validateSelection(Long buyerId, List<Long> cartItemIds) {
        Member buyer = memberRepository.findById(buyerId).orElseThrow();
        return loadSelection(buyer, cartItemIds);
    }

    /**
     * Builds the checkout page: item details, saved addresses, amount and coupon result.
     * Delisted products are removed from the list with a notice (REQ5-2 case 2).
     */
    @Transactional(readOnly = true)
    public CheckoutPreview previewCheckout(Long buyerId, List<Long> cartItemIds, String couponCode) {
        Member buyer = memberRepository.findById(buyerId).orElseThrow();
        List<CartItem> selected = loadSelection(buyer, cartItemIds);

        List<CartItem> items = new ArrayList<>();
        List<String> notices = new ArrayList<>();
        List<Long> removedIds = new ArrayList<>();
        for (CartItem item : selected) {
            if (item.getProduct().isListed()) {
                items.add(item);
            } else {
                notices.add(item.getProduct().getName() + " 已下架，已從結帳清單移除");
                removedIds.add(item.getCartItemId());
            }
        }
        if (items.isEmpty()) {
            throw new CheckoutException(Reason.EMPTY_SELECTION, "所選的商品皆已下架，請重新選擇");
        }

        int subtotal = subtotalOf(items);
        Coupon coupon = null;
        String couponError = null;
        if (hasText(couponCode)) {
            coupon = couponRepository.findByOwnerAndCodeIgnoreCase(buyer, couponCode.trim()).orElse(null);
            couponError = coupon == null ? "優惠券不存在" : coupon.checkUsable(subtotal, LocalDate.now());
            if (couponError != null) {
                coupon = null;
            }
        }
        OrderAmount amount = OrderAmount.calculate(subtotal, coupon == null ? 0 : coupon.discountFor(subtotal));

        return new CheckoutPreview(
                items.get(0).getProduct().getSeller(),
                items,
                addressRepository.findByMemberOrderByDefaultAddressDescAddressIdAsc(buyer),
                amount,
                coupon,
                couponError,
                notices,
                removedIds,
                buyer.getWalletBalance());
    }

    /**
     * Step "下訂單". Re-checks every rule, then deducts stock, creates the order,
     * pays from the wallet, marks the coupon used, removes items from the cart and
     * notifies buyer and seller.
     * <p>
     * The method runs in one transaction: if any step throws, every change is rolled
     * back (REQ5-3). Rows are locked (SELECT ... FOR UPDATE) before they are checked, so
     * two buyers cannot both buy the last item, and one wallet cannot be spent twice.
     */
    @Transactional
    public Order placeOrder(Long buyerId, List<Long> cartItemIds, Long addressId,
                            PaymentMethod paymentMethod, String couponCode) {
        return placeOrder(buyerId, cartItemIds, addressId, paymentMethod, couponCode, null);
    }

    /**
     * Same as above, but the order is only placed when the total is still the one the
     * buyer saw on the checkout page ({@code expectedTotal}). The cart may have changed in
     * another browser tab in the meantime (quantity raised, item removed), and the buyer
     * must never pay an amount they have not seen (US-04). {@code null} skips the check.
     */
    @Transactional
    public Order placeOrder(Long buyerId, List<Long> cartItemIds, Long addressId,
                            PaymentMethod paymentMethod, String couponCode, Integer expectedTotal) {
        Member buyer = memberRepository.findById(buyerId).orElseThrow();
        List<CartItem> items = loadSelection(buyer, cartItemIds);
        ShippingAddress address = resolveAddress(buyer, addressId);
        if (paymentMethod == null) {
            throw new CheckoutException(Reason.NO_PAYMENT_METHOD, "請選擇付款方式");
        }

        // 1. Lock rows in a fixed order (buyer, then products by id) to avoid deadlocks,
        //    and reload them so the checks below use the latest data.
        entityManager.refresh(buyer, LockModeType.PESSIMISTIC_WRITE);
        items.sort(Comparator.comparing(item -> item.getProduct().getProductId()));
        for (CartItem item : items) {
            entityManager.refresh(item.getProduct(), LockModeType.PESSIMISTIC_WRITE);
        }

        // 2. Re-check product status and stock (REQ5-2 cases 1 and 2).
        //    Quantities are added up per product, so two cart rows of the same product
        //    cannot both pass the check for the last pieces in stock.
        Map<Long, Integer> requestedPerProduct = new HashMap<>();
        for (CartItem item : items) {
            Product product = item.getProduct();
            if (!product.isListed()) {
                throw new CheckoutException(Reason.PRODUCT_DELISTED,
                        product.getName() + " 已下架", item.getCartItemId());
            }
            int requested = requestedPerProduct.merge(product.getProductId(), item.getQuantity(), Integer::sum);
            if (!product.hasEnoughStock(requested)) {
                throw new CheckoutException(Reason.OUT_OF_STOCK,
                        product.getName() + " 庫存不足，目前剩餘 " + product.getStock() + " 件", item.getCartItemId());
            }
        }

        // 3. Amount and coupon (REQ5-1, REQ5-2 case 3).
        int subtotal = subtotalOf(items);
        Coupon coupon = null;
        if (hasText(couponCode)) {
            coupon = couponRepository.findByOwnerAndCodeIgnoreCase(buyer, couponCode.trim())
                    .orElseThrow(() -> new CheckoutException(Reason.COUPON_INVALID, "優惠券不存在"));
            entityManager.refresh(coupon, LockModeType.PESSIMISTIC_WRITE);
            String error = coupon.checkUsable(subtotal, LocalDate.now());
            if (error != null) {
                throw new CheckoutException(Reason.COUPON_INVALID, error);
            }
        }
        OrderAmount amount = OrderAmount.calculate(subtotal, coupon == null ? 0 : coupon.discountFor(subtotal));
        if (expectedTotal != null && expectedTotal != amount.total()) {
            throw new CheckoutException(Reason.AMOUNT_CHANGED,
                    "購物車內容已變更，應付總額由 NT$" + String.format("%,d", expectedTotal)
                            + " 變為 NT$" + String.format("%,d", amount.total()) + "，請確認後再下訂單");
        }

        // 4. Payment rules (REQ5-2 cases 4 and 5).
        if (paymentMethod == PaymentMethod.COD && !amount.allowsCashOnDelivery()) {
            throw new CheckoutException(Reason.COD_LIMIT_EXCEEDED,
                    "貨到付款金額上限為 NT$" + String.format("%,d", OrderAmount.COD_LIMIT));
        }
        if (paymentMethod == PaymentMethod.EB_WALLET && !buyer.hasEnoughBalance(amount.total())) {
            throw new CheckoutException(Reason.INSUFFICIENT_BALANCE,
                    "錢包餘額不足（目前餘額 NT$" + String.format("%,d", buyer.getWalletBalance()) + "）");
        }

        // 5. All checks passed: apply the changes. They succeed or fail together.
        LocalDateTime now = LocalDateTime.now();
        for (CartItem item : items) {
            item.getProduct().deductStock(item.getQuantity());
        }

        Member seller = items.get(0).getProduct().getSeller();
        Order order = new Order(orderNumberGenerator.next(now.toLocalDate()), buyer, seller, address,
                paymentMethod, amount, coupon, now);
        for (CartItem item : items) {
            order.addItem(item.getProduct(), item.getQuantity());
        }
        order = orderRepository.save(order);

        if (paymentMethod == PaymentMethod.EB_WALLET) {
            buyer.payFromWallet(amount.total());
        }
        if (coupon != null) {
            coupon.markUsed(now);
        }
        cartItemRepository.deleteAll(items);

        String total = "NT$" + String.format("%,d", amount.total());
        notificationService.notify(buyer,
                "您的訂單 " + order.getOrderNumber() + " 已成立，應付總額 " + total + "（" + paymentMethod.getLabel() + "）。");
        notificationService.notify(seller,
                "您有一筆新訂單 " + order.getOrderNumber() + "（買家：" + buyer.getName() + "，金額 " + total + "），請盡快出貨。");
        return order;
    }

    @Transactional(readOnly = true)
    public Order findOwnOrder(Long buyerId, Long orderId) {
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null || !order.getBuyer().getMemberId().equals(buyerId)) {
            return null;
        }
        return order;
    }

    @Transactional(readOnly = true)
    public List<Order> findOrdersOf(Long buyerId) {
        Member buyer = memberRepository.findById(buyerId).orElseThrow();
        return orderRepository.findByBuyerOrderByCreatedAtDesc(buyer);
    }

    // ---- helpers ----

    private List<CartItem> loadSelection(Member buyer, List<Long> cartItemIds) {
        if (cartItemIds == null || cartItemIds.isEmpty()) {
            throw new CheckoutException(Reason.EMPTY_SELECTION, "請勾選要結帳的商品");
        }
        List<CartItem> items = new ArrayList<>(
                cartItemRepository.findByBuyerAndCartItemIdInOrderByCartItemIdAsc(buyer, cartItemIds));
        if (items.isEmpty()) {
            throw new CheckoutException(Reason.EMPTY_SELECTION, "請勾選要結帳的商品");
        }
        long sellerCount = items.stream()
                .map(item -> item.getProduct().getSeller().getMemberId())
                .distinct()
                .count();
        if (sellerCount > 1) {
            throw new CheckoutException(Reason.MIXED_SELLERS, "請一次結帳同一賣家的商品");
        }
        if (items.get(0).getProduct().getSeller().getMemberId().equals(buyer.getMemberId())) {
            throw new CheckoutException(Reason.OWN_PRODUCT, "不能購買自己的商品");
        }
        return items;
    }

    private ShippingAddress resolveAddress(Member buyer, Long addressId) {
        ShippingAddress address = addressId == null ? null : addressRepository.findById(addressId).orElse(null);
        if (address == null || !address.belongsTo(buyer)) {
            throw new CheckoutException(Reason.NO_ADDRESS, "請先新增收件地址");
        }
        return address;
    }

    private static int subtotalOf(List<CartItem> items) {
        return items.stream().mapToInt(CartItem::getSubtotal).sum();
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }
}
