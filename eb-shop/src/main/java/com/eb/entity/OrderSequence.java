package com.eb.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Last order sequence number used on one day (the 4-digit part of the order number).
 * Locked with SELECT ... FOR UPDATE while an order is placed, so two buyers
 * can never receive the same order number.
 */
@Entity
@Table(name = "order_sequence")
public class OrderSequence {

    public static final int MAX_PER_DAY = 9999;

    /** yyyyMMdd */
    @Id
    @Column(length = 8)
    private String dayKey;

    @Column(nullable = false)
    private int lastSeq;

    protected OrderSequence() {}

    public OrderSequence(String dayKey, int lastSeq) {
        this.dayKey = dayKey;
        this.lastSeq = lastSeq;
    }

    /** Returns the next sequence number of the day. */
    public int advance() {
        if (lastSeq >= MAX_PER_DAY) {
            throw new IllegalStateException("daily order number sequence exhausted");
        }
        return ++lastSeq;
    }

    public String getDayKey() { return dayKey; }
    public int getLastSeq() { return lastSeq; }
}
