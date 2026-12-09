package com.eb.web;

import com.eb.service.CartException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reads the quantity inputs of the cart page. Each input is named
 * {@code qty_<cartItemId>} and belongs to the cart page's checkout form, so the
 * quantities are sent both by "更新" and by "去結帳".
 */
final class CartQuantityParams {

    static final String PREFIX = "qty_";

    private CartQuantityParams() {}

    /** @return cartItemId -> quantity, in the order the inputs appear on the page */
    static Map<Long, Integer> parse(Map<String, String> params) {
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (!entry.getKey().startsWith(PREFIX)) {
                continue;
            }
            try {
                Long cartItemId = Long.valueOf(entry.getKey().substring(PREFIX.length()));
                quantities.put(cartItemId, Integer.parseInt(entry.getValue().trim()));
            } catch (NumberFormatException e) {
                throw new CartException("請輸入正確的數量");
            }
        }
        return quantities;
    }
}
