package com.eb.service;

import com.eb.entity.CartItem;
import com.eb.entity.Coupon;
import com.eb.entity.Member;
import com.eb.entity.OrderAmount;
import com.eb.entity.ShippingAddress;

import java.util.List;

/**
 * Everything the checkout page shows (REQ5 step "系統顯示結帳頁").
 *
 * @param seller            the single seller of all items
 * @param items             items being checked out
 * @param addresses         buyer's saved addresses, default first; empty means "請先新增收件地址"
 * @param amount            subtotal / discount / shipping fee / total
 * @param appliedCoupon     coupon applied to the amount, or null
 * @param couponError       why the entered coupon was rejected, or null
 * @param notices           messages about items removed from the checkout list (e.g. delisted)
 * @param removedCartItemIds cart items removed from the checkout list
 * @param walletBalance     buyer's current EB Wallet balance
 */
public record CheckoutPreview(
        Member seller,
        List<CartItem> items,
        List<ShippingAddress> addresses,
        OrderAmount amount,
        Coupon appliedCoupon,
        String couponError,
        List<String> notices,
        List<Long> removedCartItemIds,
        int walletBalance) {

    public boolean hasAddress() {
        return !addresses.isEmpty();
    }

    public boolean codAllowed() {
        return amount.allowsCashOnDelivery();
    }

    public boolean walletEnough() {
        return walletBalance >= amount.total();
    }
}
