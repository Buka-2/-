package com.eb.repository;

import com.eb.entity.Coupon;
import com.eb.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CouponRepository extends JpaRepository<Coupon, Long> {
    Optional<Coupon> findByOwnerAndCodeIgnoreCase(Member owner, String code);

    List<Coupon> findByOwnerOrderByCouponIdAsc(Member owner);
}
