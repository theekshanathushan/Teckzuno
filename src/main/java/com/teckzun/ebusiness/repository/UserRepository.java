package com.teckzun.ebusiness.repository;

import com.teckzun.ebusiness.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // Required for Spring Security (CustomUserDetailsService) to log users in
    Optional<User> findByEmail(String email);

    // Required for UserService to prevent duplicate registrations
    boolean existsByEmail(String email);

    // ==========================================
    // NEW METHODS FOR ANALYTICS DASHBOARD
    // ==========================================

    // Fetches users registered after a specific date (e.g., the last 30 days)
    // This is essential for generating the "Daily Registrations" bar chart.
    List<User> findByCreatedAtAfter(LocalDateTime date);

    // =========================================================
    // OPTIONAL HELPER METHODS FOR FUTURE EXPANSION
    // =========================================================

    // Example: If you want to do backend-based searching instead of JS filtering
    // List<User> findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase(String name, String email);

    // Example: If you want to fetch only active customers directly from the database
    // List<User> findByEnabledTrue();
}