package com.teckzun.ebusiness.repository;

import com.teckzun.ebusiness.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    // Existing method: find products by their category
    List<Product> findByCategory(String category);

    // ==========================================
    // METHODS FOR ANALYTICS DASHBOARD
    // ==========================================

    // Fetches the top 5 products sorted by how many times they have been sold
    List<Product> findTop5ByOrderBySoldQuantityDesc();

    // Fetches products that have less stock than the provided threshold (e.g., < 10)
    List<Product> findByStockQuantityLessThan(int threshold);

    // ==========================================
    // OPTIONAL: HANDY SEARCH METHODS
    // ==========================================

    // Useful for the Admin Panel search bar to find products by name
    List<Product> findByNameContainingIgnoreCase(String name);

    // Note: Standard save(), findById(), and delete() methods are automatically
    // provided by JpaRepository, which will flawlessly handle your new
    // keyFeatures, specifications, and multiple image URLs!
}