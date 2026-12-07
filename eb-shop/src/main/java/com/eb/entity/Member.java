package com.eb.entity;

import jakarta.persistence.*;

/**
 * A registered member. Every member can act as both Buyer and Seller (REQ1).
 */
@Entity
@Table(name = "member")
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long memberId;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String name;

    /** Shop name shown to buyers when this member sells products. */
    private String shopName;

    private String phone;

    /** EB Wallet balance in NT$ (integer dollars). */
    @Column(nullable = false)
    private int walletBalance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MemberStatus status = MemberStatus.ACTIVE;

    protected Member() {}

    public Member(String email, String passwordHash, String name, String shopName, String phone, int walletBalance) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.name = name;
        this.shopName = shopName;
        this.phone = phone;
        this.walletBalance = walletBalance;
    }

    public boolean hasEnoughBalance(int amount) {
        return walletBalance >= amount;
    }

    /** Deducts the order total from the EB Wallet (REQ5). */
    public void payFromWallet(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("amount must not be negative");
        }
        if (!hasEnoughBalance(amount)) {
            throw new IllegalStateException("insufficient wallet balance");
        }
        walletBalance -= amount;
    }

    public boolean isSuspended() {
        return status == MemberStatus.SUSPENDED;
    }

    /** Name used when this member appears as a seller. */
    public String getSellerDisplayName() {
        return shopName != null && !shopName.isBlank() ? shopName : name;
    }

    public Long getMemberId() { return memberId; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getName() { return name; }
    public String getShopName() { return shopName; }
    public String getPhone() { return phone; }
    public int getWalletBalance() { return walletBalance; }
    public MemberStatus getStatus() { return status; }
    public void setStatus(MemberStatus status) { this.status = status; }
}
