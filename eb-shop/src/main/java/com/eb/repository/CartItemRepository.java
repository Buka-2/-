package com.eb.repository;

import com.eb.entity.CartItem;
import com.eb.entity.Member;
import com.eb.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    List<CartItem> findByBuyerOrderByCartItemIdAsc(Member buyer);

    /** Only returns items that belong to the given buyer (NFR-S2). */
    List<CartItem> findByBuyerAndCartItemIdInOrderByCartItemIdAsc(Member buyer, Collection<Long> cartItemIds);

    Optional<CartItem> findByBuyerAndProduct(Member buyer, Product product);

    long countByBuyer(Member buyer);
}
