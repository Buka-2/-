package com.eb.web;

import com.eb.repository.MemberRepository;
import com.eb.service.CartService;
import com.eb.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Adds the logged-in member and header badges to every page. */
@ControllerAdvice
public class GlobalModelAdvice {

    private final MemberRepository memberRepository;
    private final CartService cartService;
    private final NotificationService notificationService;

    public GlobalModelAdvice(MemberRepository memberRepository, CartService cartService,
                             NotificationService notificationService) {
        this.memberRepository = memberRepository;
        this.cartService = cartService;
        this.notificationService = notificationService;
    }

    @ModelAttribute
    public void addHeaderData(HttpServletRequest request, Model model) {
        HttpSession session = request.getSession(false);
        if (session == null) return;
        Object memberId = session.getAttribute(SessionKeys.MEMBER_ID);
        if (memberId == null) return;
        memberRepository.findById((Long) memberId).ifPresent(member -> {
            model.addAttribute("currentMember", member);
            model.addAttribute("cartCount", cartService.countItems(member));
            model.addAttribute("unreadCount", notificationService.countUnread(member));
        });
    }
}
