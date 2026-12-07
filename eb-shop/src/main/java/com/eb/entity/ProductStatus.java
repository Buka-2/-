package com.eb.entity;

public enum ProductStatus {
    PENDING_REVIEW("待審核"),
    LISTED("已上架"),
    DELISTED("已下架");

    private final String label;

    ProductStatus(String label) { this.label = label; }

    public String getLabel() { return label; }
}
