package com.eb.repository;

import com.eb.entity.OrderSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface OrderSequenceRepository extends JpaRepository<OrderSequence, String> {

    /** SELECT ... FOR UPDATE: other transactions wait here until the current one finishes. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from OrderSequence s where s.dayKey = :dayKey")
    Optional<OrderSequence> findForUpdate(@Param("dayKey") String dayKey);
}
