package com.eb.service;

import com.eb.entity.Member;
import com.eb.entity.Notification;
import com.eb.repository.MemberRepository;
import com.eb.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final MemberRepository memberRepository;

    public NotificationService(NotificationRepository notificationRepository, MemberRepository memberRepository) {
        this.notificationRepository = notificationRepository;
        this.memberRepository = memberRepository;
    }

    @Transactional
    public Notification notify(Member recipient, String message) {
        return notificationRepository.save(new Notification(recipient, message, LocalDateTime.now()));
    }

    @Transactional(readOnly = true)
    public List<Notification> listFor(Long memberId) {
        Member member = memberRepository.findById(memberId).orElseThrow();
        return notificationRepository.findByRecipientOrderByCreatedAtDescNotificationIdDesc(member);
    }

    @Transactional
    public void markAllRead(Long memberId) {
        Member member = memberRepository.findById(memberId).orElseThrow();
        notificationRepository.findByRecipientOrderByCreatedAtDescNotificationIdDesc(member)
                .forEach(Notification::markRead);
    }

    @Transactional(readOnly = true)
    public long countUnread(Member member) {
        return notificationRepository.countByRecipientAndReadFalse(member);
    }
}
