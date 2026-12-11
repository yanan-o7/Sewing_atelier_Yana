package com.example.atelier.repository;

import com.example.atelier.entity.*;
import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {
  List<Order> findByClientIdOrderByIdDesc(Long id);

  List<Order> findAllByOrderByIdDesc();

  Optional<Order> findByMasterIdAndStatus(Long id, OrderStatus status);

  boolean existsByMasterIdAndStatus(Long id, OrderStatus status);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select o from Order o where o.id=:id")
  Optional<Order> lock(@Param("id") Long id);
}
