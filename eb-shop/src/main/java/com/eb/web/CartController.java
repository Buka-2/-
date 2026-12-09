package com.eb.web;

import com.eb.service.CartException;
import com.eb.service.CartService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;

@Controller
@RequestMapping("/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public String view(HttpSession session, Model model) {
        model.addAttribute("groups", cartService.getCartGroupedBySeller(memberId(session)));
        return "cart";
    }

    @PostMapping("/add")
    public String add(@RequestParam Long productId, HttpSession session, RedirectAttributes redirect) {
        try {
            cartService.addToCart(memberId(session), productId);
            redirect.addFlashAttribute("toast", "已加入購物車");
        } catch (CartException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/products";
    }

    /** "更新": saves every quantity shown on the cart page. */
    @PostMapping("/quantities")
    public String updateQuantities(@RequestParam Map<String, String> params,
                                   HttpSession session, RedirectAttributes redirect) {
        try {
            cartService.updateQuantities(memberId(session), CartQuantityParams.parse(params));
            redirect.addFlashAttribute("toast", "數量已更新");
        } catch (CartException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/cart";
    }

    @PostMapping("/{cartItemId}/delete")
    public String remove(@PathVariable Long cartItemId, HttpSession session, RedirectAttributes redirect) {
        try {
            cartService.remove(memberId(session), cartItemId);
            redirect.addFlashAttribute("toast", "已從購物車移除");
        } catch (CartException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/cart";
    }

    private Long memberId(HttpSession session) {
        return (Long) session.getAttribute(SessionKeys.MEMBER_ID);
    }
}
