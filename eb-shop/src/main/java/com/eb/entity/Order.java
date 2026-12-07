package com.eb.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * An order for products of a single seller. Core object of the State-chart diagram.
 *
 * <pre>
 *   [placed] --> TO_SHIP --ship()--> SHIPPED --confirmReceipt()--> COMPLETED
 *                   |
 *                   +--cancel()--> CANCELLED
 * </pre>
 *
 * Only placing an order (TO_SHIP) is implemented in the UI; the other transitions
 * belong to use cases outside this project's scope and are kept here so the
 * State-chart diagram can reference them.
 */
@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long orderId;

    /** EB + yyyyMMdd + 4-digit sequence, e.g. EB202612020001. */
    @Column(nullable = false, unique = true, length = 14)
    private String orderNumber;

    @ManyToOne(optional = false)
    @JoinColumn(name = "buyer_id", nullable = false)
    private Member buyer;

    @ManyToOne(optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private Member seller;

    // Shipping address is copied, so later edits to the address book do not change the order.
    @Column(nullable = false)
    private String recipientName;

    @Column(nullable = false)
    private String recipientPhone;

    @Column(nullable = false)
    private String shippingAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod paymentMethod;

    @Column(nullable = false)
    private int subtotal;

    @Column(nullable = false)
    private int discount;

    @Column(nullable = false)
    private int shippingFee;

    @Column(nullable = false)
    private int totalAmount;

    @ManyToOne
    @JoinColumn(name = "coupon_id")
    private Coupon coupon;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private String trackingNumber;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {}

    public Order(String orderNumber, Member buyer, Member seller, ShippingAddress address,
                 PaymentMethod paymentMethod, OrderAmount amount, Coupon coupon, LocalDateTime createdAt) {
        this.orderNumber = orderNumber;
        this.buyer = buyer;
        this.seller = seller;
        this.recipientName = address.getRecipientName();
        this.recipientPhone = address.getRecipientPhone();
        this.shippingAddress = address.getAddress();
        this.paymentMethod = paymentMethod;
        this.subtotal = amount.subtotal();
        this.discount = amount.discount();
        this.shippingFee = amount.shippingFee();
        this.totalAmount = amount.total();
        this.coupon = coupon;
        this.createdAt = createdAt;
        this.status = OrderStatus.TO_SHIP;
    }

    public void addItem(Product product, int quantity) {
        items.add(new OrderItem(this, product, quantity));
    }

    // ---- State transitions (State-chart diagram) ----

    /** TO_SHIP -> SHIPPED (Ship Order, REQ10). */
    public void ship(String trackingNumber) {
        requireStatus(OrderStatus.TO_SHIP, "ship");
        this.trackingNumber = trackingNumber;
        this.status = OrderStatus.SHIPPED;
    }

    /** SHIPPED -> COMPLETED (Confirm Receipt, REQ7). */
    public void confirmReceipt() {
        requireStatus(OrderStatus.SHIPPED, "confirm receipt");
        this.status = OrderStatus.COMPLETED;
    }

    /** TO_SHIP -> CANCELLED (Cancel Order, REQ6). */
    public void cancel() {
        requireStatus(OrderStatus.TO_SHIP, "cancel");
        this.status = OrderStatus.CANCELLED;
    }

    private void requireStatus(OrderStatus expected, String action) {
        if (status != expected) {
            throw new IllegalStateException("cannot " + action + " an order in status " + status);
        }
    }

    public Long getOrderId() { return orderId; }
    public String getOrderNumber() { return orderNumber; }
    public Member getBuyer() { return buyer; }
    public Member getSeller() { return seller; }
    public String getRecipientName() { return recipientName; }
    public String getRecipientPhone() { return recipientPhone; }
    public String getShippingAddress() { return shippingAddress; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public int getSubtotal() { return subtotal; }
    public int getDiscount() { return discount; }
    public int getShippingFee() { return shippingFee; }
    public int getTotalAmount() { return totalAmount; }
    public Coupon getCoupon() { return coupon; }
    public OrderStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getTrackingNumber() { return trackingNumber; }
    public List<OrderItem> getItems() { return Collections.unmodifiableList(items); }
}
