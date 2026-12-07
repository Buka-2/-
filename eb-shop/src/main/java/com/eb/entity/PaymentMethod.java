package com.eb.entity;

public enum PaymentMethod {
    EB_WALLET("平台錢包"),
    COD("貨到付款");

    private final String label;

    PaymentMethod(String label) { this.label = label; }

    public String getLabel() { return label; }
}
