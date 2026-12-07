package com.eb.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A single-use coupon held by one buyer (REQ5-1 rule 3).
 * Example: "滿 500 折 50" = minSpend 500, discountAmount 50.
 */
@Entity
@Table(name = "coupon",
        uniqueConstraints = @UniqueConstraint(columnNames = {"owner_id", "code"}))
public class Coupon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long couponId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private Member owner;

    @Column(nullable = false, length = 30)
    private String code;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private int discountAmount;

    @Column(nullable = false)
    private int minSpend;

    /** Last valid day (inclusive). */
    @Column(nullable = false)
    private LocalDate validUntil;

    @Column(nullable = false)
    private boolean used;

    private LocalDateTime usedAt;

    protected Coupon() {}

    public Coupon(Member owner, String code, String title, int discountAmount, int minSpend, LocalDate validUntil) {
        this.owner = owner;
        this.code = code;
        this.title = title;
        this.discountAmount = discountAmount;
        this.minSpend = minSpend;
        this.validUntil = validUntil;
    }

    /**
     * Checks whether this coupon can be applied to an order.
     *
     * @param subtotal product subtotal before discount
     * @param today    the current date
     * @return null when usable, otherwise the error message shown to the buyer (REQ5-2 case 3)
     */
    public String checkUsable(int subtotal, LocalDate today) {
        if (used) {
            return "優惠券已使用";
        }
        if (today.isAfter(validUntil)) {
            return "優惠券已過期";
        }
        if (subtotal < minSpend) {
            return "未達最低消費 NT$" + String.format("%,d", minSpend);
        }
        return null;
    }

    /** Discount may not exceed the subtotal (REQ5-1 rule 3). */
    public int discountFor(int subtotal) {
        return Math.min(discountAmount, subtotal);
    }

    public void markUsed(LocalDateTime when) {
        if (used) {
            throw new IllegalStateException("coupon already used");
        }
        this.used = true;
        this.usedAt = when;
    }

    public Long getCouponId() { return couponId; }
    public Member getOwner() { return owner; }
    public String getCode() { return code; }
    public String getTitle() { return title; }
    public int getDiscountAmount() { return discountAmount; }
    public int getMinSpend() { return minSpend; }
    public LocalDate getValidUntil() { return validUntil; }
    public boolean isUsed() { return used; }
    public LocalDateTime getUsedAt() { return usedAt; }
}
