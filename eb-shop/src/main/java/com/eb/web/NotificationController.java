package com.eb.web;

import com.eb.entity.Notification;
import com.eb.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Controller
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/notifications")
    public String list(HttpSession session, Model model) {
        Long memberId = (Long) session.getAttribute(SessionKeys.MEMBER_ID);
        List<Notification> notifications = notificationService.listFor(memberId);
        // remember which ones were unread so the page can highlight them, then mark all read
        Set<Long> unreadIds = notifications.stream()
                .filter(n -> !n.isRead())
                .map(Notification::getNotificationId)
                .collect(Collectors.toSet());
        notificationService.markAllRead(memberId);
        model.addAttribute("notifications", notifications);
        model.addAttribute("unreadIds", unreadIds);
        model.addAttribute("unreadCount", 0L);
        return "notifications";
    }
}
