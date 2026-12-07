package com.eb.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** In-site notification (站內通知). */
@Entity
@Table(name = "notification")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long notificationId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private Member recipient;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    protected Notification() {}

    public Notification(Member recipient, String message, LocalDateTime createdAt) {
        this.recipient = recipient;
        this.message = message;
        this.createdAt = createdAt;
    }

    public void markRead() {
        this.read = true;
    }

    public Long getNotificationId() { return notificationId; }
    public Member getRecipient() { return recipient; }
    public String getMessage() { return message; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isRead() { return read; }
}
