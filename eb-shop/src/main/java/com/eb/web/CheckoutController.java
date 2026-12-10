package com.eb.web;

import com.eb.entity.Order;
import com.eb.entity.PaymentMethod;
import com.eb.entity.ShippingAddress;
import com.eb.service.CartException;
import com.eb.service.CartService;
import com.eb.service.CheckoutException;
import com.eb.service.CheckoutPreview;
import com.eb.service.OrderService;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * UC-01 Place Order: 購物車勾選 → 結帳頁 → 下訂單 → 訂單成立.
 * The selection, coupon, address and payment choice of the in-progress checkout
 * are kept in the session.
 */
@Controller
public class CheckoutController {

    private static final Logger log = LoggerFactory.getLogger(CheckoutController.class);

    private final OrderService orderService;
    private final CartService cartService;

    public CheckoutController(OrderService orderService, CartService cartService) {
        this.orderService = orderService;
        this.cartService = cartService;
    }

    /**
     * Cart page "去結帳". Quantities the buyer changed on the cart page are saved first,
     * so checkout uses them even if "更新" was not pressed.
     */
    @PostMapping("/checkout")
    public String start(@RequestParam(name = "cartItemIds", required = false) List<Long> cartItemIds,
                        @RequestParam Map<String, String> params,
                        HttpSession session, RedirectAttributes redirect) {
        try {
            cartService.updateQuantities(memberId(session), CartQuantityParams.parse(params));
            orderService.validateSelection(memberId(session), cartItemIds);
        } catch (CartException | CheckoutException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/cart";
        }
        clearCheckout(session);
        session.setAttribute(SessionKeys.CHECKOUT_ITEM_IDS, new ArrayList<>(cartItemIds));
        return "redirect:/checkout";
    }

    /** Checkout page. */
    @GetMapping("/checkout")
    public String show(HttpSession session, Model model, RedirectAttributes redirect) {
        List<Long> itemIds = selectedItemIds(session);
        if (itemIds == null) {
            return "redirect:/cart";
        }
        String couponCode = (String) session.getAttribute(SessionKeys.CHECKOUT_COUPON);

        CheckoutPreview preview;
        try {
            preview = orderService.previewCheckout(memberId(session), itemIds, couponCode);
        } catch (CheckoutException e) {
            clearCheckout(session);
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/cart";
        }

        // Delisted items were dropped from the list: keep the session in sync.
        if (!preview.removedCartItemIds().isEmpty()) {
            itemIds.removeAll(preview.removedCartItemIds());
            session.setAttribute(SessionKeys.CHECKOUT_ITEM_IDS, itemIds);
        }
        // An invalid coupon is not applied and is forgotten, so the buyer can try another one.
        if (preview.couponError() != null) {
            session.removeAttribute(SessionKeys.CHECKOUT_COUPON);
            model.addAttribute("enteredCoupon", couponCode);
        }

        model.addAttribute("preview", preview);
        model.addAttribute("selectedAddressId", selectedAddressId(session, preview));
        model.addAttribute("selectedPayment", selectedPayment(session, preview));
        return "checkout";
    }

    /** "套用" / "移除" coupon. Also remembers the address and payment the buyer picked. */
    @PostMapping("/checkout/coupon")
    public String coupon(@RequestParam(required = false) String couponCode,
                         @RequestParam(required = false) Long addressId,
                         @RequestParam(required = false) PaymentMethod paymentMethod,
                         @RequestParam(defaultValue = "apply") String action,
                         HttpSession session) {
        rememberChoices(session, addressId, paymentMethod);
        if ("remove".equals(action) || couponCode == null || couponCode.isBlank()) {
            session.removeAttribute(SessionKeys.CHECKOUT_COUPON);
        } else {
            session.setAttribute(SessionKeys.CHECKOUT_COUPON, couponCode.trim());
        }
        return "redirect:/checkout";
    }

    /** "下訂單". */
    @PostMapping("/checkout/place")
    public String place(@RequestParam(required = false) Long addressId,
                        @RequestParam(required = false) PaymentMethod paymentMethod,
                        @RequestParam(required = false) Integer expectedTotal,
                        HttpSession session, RedirectAttributes redirect) {
        List<Long> itemIds = selectedItemIds(session);
        if (itemIds == null) {
            return "redirect:/cart";
        }
        rememberChoices(session, addressId, paymentMethod);
        String couponCode = (String) session.getAttribute(SessionKeys.CHECKOUT_COUPON);

        try {
            // expectedTotal = the total shown on the checkout page; if the cart changed in
            // another tab, the order is not placed and the page shows the new amount.
            Order order = orderService.placeOrder(memberId(session), itemIds, addressId, paymentMethod,
                    couponCode, expectedTotal);
            clearCheckout(session);
            return "redirect:/orders/" + order.getOrderId() + "/success";
        } catch (CheckoutException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            switch (e.getReason()) {
                case OUT_OF_STOCK, EMPTY_SELECTION, MIXED_SELLERS, OWN_PRODUCT -> {
                    // REQ5-2 case 1: back to the cart so the buyer can change quantities.
                    clearCheckout(session);
                    return "redirect:/cart";
                }
                case PRODUCT_DELISTED -> {
                    // REQ5-2 case 2: remove the item from the checkout list.
                    itemIds.remove(e.getCartItemId());
                    session.setAttribute(SessionKeys.CHECKOUT_ITEM_IDS, itemIds);
                    return itemIds.isEmpty() ? "redirect:/cart" : "redirect:/checkout";
                }
                case COUPON_INVALID -> {
                    session.removeAttribute(SessionKeys.CHECKOUT_COUPON);
                    return "redirect:/checkout";
                }
                default -> {
                    return "redirect:/checkout";
                }
            }
        } catch (RuntimeException e) {
            // REQ5-3: the transaction has been rolled back.
            log.error("Place order failed", e);
            redirect.addFlashAttribute("error", "下單失敗，請稍後再試");
            return "redirect:/checkout";
        }
    }

    // ---- helpers ----

    private Long memberId(HttpSession session) {
        return (Long) session.getAttribute(SessionKeys.MEMBER_ID);
    }

    @SuppressWarnings("unchecked")
    private List<Long> selectedItemIds(HttpSession session) {
        List<Long> ids = (List<Long>) session.getAttribute(SessionKeys.CHECKOUT_ITEM_IDS);
        return ids == null || ids.isEmpty() ? null : ids;
    }

    private void rememberChoices(HttpSession session, Long addressId, PaymentMethod paymentMethod) {
        if (addressId != null) session.setAttribute(SessionKeys.CHECKOUT_ADDRESS_ID, addressId);
        if (paymentMethod != null) session.setAttribute(SessionKeys.CHECKOUT_PAYMENT, paymentMethod);
    }

    private Long selectedAddressId(HttpSession session, CheckoutPreview preview) {
        Long chosen = (Long) session.getAttribute(SessionKeys.CHECKOUT_ADDRESS_ID);
        if (chosen != null && preview.addresses().stream().anyMatch(a -> a.getAddressId().equals(chosen))) {
            return chosen;
        }
        // default address comes first in the list
        return preview.addresses().stream().findFirst().map(ShippingAddress::getAddressId).orElse(null);
    }

    private PaymentMethod selectedPayment(HttpSession session, CheckoutPreview preview) {
        PaymentMethod chosen = (PaymentMethod) session.getAttribute(SessionKeys.CHECKOUT_PAYMENT);
        if (chosen == PaymentMethod.COD && !preview.codAllowed()) {
            return PaymentMethod.EB_WALLET;
        }
        return chosen != null ? chosen : PaymentMethod.EB_WALLET;
    }

    private void clearCheckout(HttpSession session) {
        session.removeAttribute(SessionKeys.CHECKOUT_ITEM_IDS);
        session.removeAttribute(SessionKeys.CHECKOUT_COUPON);
        session.removeAttribute(SessionKeys.CHECKOUT_ADDRESS_ID);
        session.removeAttribute(SessionKeys.CHECKOUT_PAYMENT);
    }
}
