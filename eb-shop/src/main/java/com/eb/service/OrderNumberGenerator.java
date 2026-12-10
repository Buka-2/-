package com.eb.service;

import com.eb.entity.OrderSequence;
import com.eb.repository.OrderRepository;
import com.eb.repository.OrderSequenceRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Creates order numbers: EB + yyyyMMdd + 4-digit sequence (e.g. EB202612020001).
 * <p>
 * {@link #next} must be called inside the place-order transaction. It locks the
 * day's sequence row, so concurrent orders get different numbers, and a failed order
 * rolls its number back too (no gaps).
 */
@Component
public class OrderNumberGenerator {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final OrderSequenceRepository sequenceRepository;
    private final OrderRepository orderRepository;
    private final TransactionTemplate newTransaction;

    public OrderNumberGenerator(OrderSequenceRepository sequenceRepository, OrderRepository orderRepository,
                                PlatformTransactionManager transactionManager) {
        this.sequenceRepository = sequenceRepository;
        this.orderRepository = orderRepository;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public String next(LocalDate date) {
        String day = date.format(DAY);
        OrderSequence sequence = sequenceRepository.findForUpdate(day).orElse(null);
        if (sequence == null) {
            createRow(day);
            sequence = sequenceRepository.findForUpdate(day).orElseThrow();
        }
        return "EB" + day + String.format("%04d", sequence.advance());
    }

    /**
     * Creates the first row of a day in its own transaction so that it is visible
     * to everyone at once. If another buyer created it first, that is fine.
     */
    private void createRow(String day) {
        try {
            newTransaction.executeWithoutResult(status -> {
                if (!sequenceRepository.existsById(day)) {
                    sequenceRepository.saveAndFlush(new OrderSequence(day, lastUsedIn(day)));
                }
            });
        } catch (RuntimeException alreadyCreatedByAnotherBuyer) {
            // the row exists now; findForUpdate in next() will pick it up
        }
    }

    /** Orders placed before the sequence table existed (older ./data folders). */
    private int lastUsedIn(String day) {
        String prefix = "EB" + day;
        return orderRepository.findTopByOrderNumberStartingWithOrderByOrderNumberDesc(prefix)
                .map(last -> Integer.parseInt(last.getOrderNumber().substring(prefix.length())))
                .orElse(0);
    }
}
