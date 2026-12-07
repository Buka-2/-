package com.eb.repository;

import com.eb.entity.Member;
import com.eb.entity.ShippingAddress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShippingAddressRepository extends JpaRepository<ShippingAddress, Long> {
    /** Default address first. */
    List<ShippingAddress> findByMemberOrderByDefaultAddressDescAddressIdAsc(Member member);
}
