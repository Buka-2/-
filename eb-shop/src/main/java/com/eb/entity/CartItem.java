package com.eb.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "cart_item")
public class CartItem {

    /** REQ4: quantity of one cart item may not exceed 99. */
    public static final int MAX_QUANTITY = 99;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long cartItemId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "buyer_id", nullable = false)
    private Member buyer;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private int quantity;

    protected CartItem() {}

    public CartItem(Member buyer, Product product, int quantity) {
        this.buyer = buyer;
        this.product = product;
        this.quantity = quantity;
    }

    public int getSubtotal() {
        return product.getPrice() * quantity;
    }

    public boolean belongsTo(Member someone) {
        return buyer.getMemberId().equals(someone.getMemberId());
    }

    public Long getCartItemId() { return cartItemId; }
    public Member getBuyer() { return buyer; }
    public Product getProduct() { return product; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
}
