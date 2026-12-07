package com.eb.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "product")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long productId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private Member seller;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false)
    private String category;

    /** Unit price in NT$ (integer dollars). */
    @Column(nullable = false)
    private int price;

    @Column(nullable = false)
    private int stock;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductStatus status;

    /** Emoji used as a placeholder picture in the demo UI. */
    private String icon;

    protected Product() {}

    public Product(Member seller, String name, String category, int price, int stock, ProductStatus status, String icon) {
        this.seller = seller;
        this.name = name;
        this.category = category;
        this.price = price;
        this.stock = stock;
        this.status = status;
        this.icon = icon;
    }

    public boolean isListed() {
        return status == ProductStatus.LISTED;
    }

    public boolean hasEnoughStock(int quantity) {
        return stock >= quantity;
    }

    /** Deducts stock when an order is placed (REQ5). */
    public void deductStock(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        if (!isListed()) {
            throw new IllegalStateException("product is not listed");
        }
        if (!hasEnoughStock(quantity)) {
            throw new IllegalStateException("insufficient stock");
        }
        stock -= quantity;
    }

    public Long getProductId() { return productId; }
    public Member getSeller() { return seller; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public int getPrice() { return price; }
    public int getStock() { return stock; }
    public ProductStatus getStatus() { return status; }
    public void setStatus(ProductStatus status) { this.status = status; }
    public String getIcon() { return icon; }
}
