package com.eb.entity;

/** Order states (State-chart core object: Order). */
public enum OrderStatus {
    TO_SHIP("待出貨"),
    SHIPPED("運送中"),
    COMPLETED("已完成"),
    CANCELLED("已取消");

    private final String label;

    OrderStatus(String label) { this.label = label; }

    public String getLabel() { return label; }
}
