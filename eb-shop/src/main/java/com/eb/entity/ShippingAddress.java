package com.eb.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "shipping_address")
public class ShippingAddress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long addressId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(nullable = false)
    private String recipientName;

    @Column(nullable = false)
    private String recipientPhone;

    @Column(nullable = false)
    private String address;

    @Column(nullable = false)
    private boolean defaultAddress;

    protected ShippingAddress() {}

    public ShippingAddress(Member member, String recipientName, String recipientPhone, String address, boolean defaultAddress) {
        this.member = member;
        this.recipientName = recipientName;
        this.recipientPhone = recipientPhone;
        this.address = address;
        this.defaultAddress = defaultAddress;
    }

    public boolean belongsTo(Member someone) {
        return member.getMemberId().equals(someone.getMemberId());
    }

    /** One-line label for the address drop-down. */
    public String getLabel() {
        return recipientName + "｜" + recipientPhone + "｜" + address;
    }

    public Long getAddressId() { return addressId; }
    public Member getMember() { return member; }
    public String getRecipientName() { return recipientName; }
    public String getRecipientPhone() { return recipientPhone; }
    public String getAddress() { return address; }
    public boolean isDefaultAddress() { return defaultAddress; }
}
