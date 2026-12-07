package com.eb.repository;

import com.eb.entity.Member;
import com.eb.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    /** Latest order number of a day, used to generate the next 4-digit sequence. */
    Optional<Order> findTopByOrderNumberStartingWithOrderByOrderNumberDesc(String prefix);

    List<Order> findByBuyerOrderByCreatedAtDesc(Member buyer);
}
