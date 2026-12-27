package com.teckzun.ebusiness.repository;

import com.teckzun.ebusiness.model.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    @Query("SELECT SUM(o.totalAmount) FROM Order o")
    BigDecimal getTotalSales();

    long count();

    List<Order> findByOrderDateAfter(LocalDateTime date);

    List<Order> findByStatus(String status);

    // --- NEW: Find orders specifically for the logged-in user ---
    List<Order> findByUserId(Long userId);
}