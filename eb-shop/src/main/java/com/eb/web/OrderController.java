package com.eb.web;

import com.eb.entity.Order;
import com.eb.service.OrderService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /** "訂單成立" page shown right after placing an order. */
    @GetMapping("/orders/{orderId}/success")
    public String success(@PathVariable Long orderId, HttpSession session, Model model) {
        Order order = orderService.findOwnOrder(memberId(session), orderId);
        if (order == null) {
            return "redirect:/orders";
        }
        model.addAttribute("order", order);
        return "order-success";
    }

    /** Order detail opened from the order list; buyer's own orders only (NFR-S2). */
    @GetMapping("/orders/{orderId}")
    public String detail(@PathVariable Long orderId, HttpSession session, Model model) {
        Order order = orderService.findOwnOrder(memberId(session), orderId);
        if (order == null) {
            return "redirect:/orders";
        }
        model.addAttribute("order", order);
        return "order-detail";
    }

    /** Buyer's own orders only (NFR-S2). */
    @GetMapping("/orders")
    public String list(HttpSession session, Model model) {
        model.addAttribute("orders", orderService.findOrdersOf(memberId(session)));
        return "orders";
    }

    private Long memberId(HttpSession session) {
        return (Long) session.getAttribute(SessionKeys.MEMBER_ID);
    }
}
