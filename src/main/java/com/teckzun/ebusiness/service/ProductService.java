package com.teckzun.ebusiness.service;

import com.teckzun.ebusiness.dto.ProductDto;
import com.teckzun.ebusiness.model.Product;
import com.teckzun.ebusiness.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ProductService {

    @Autowired
    private ProductRepository productRepository;

    @Cacheable("products")
    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    public Page<Product> searchProducts(String category, String search, Pageable pageable) {
        return productRepository.searchProducts(category, search, pageable);
    }

    public List<Product> getProductsByCategory(String category) {
        return productRepository.findByCategory(category);
    }

    public Optional<Product> getProductById(Long id) {
        return productRepository.findById(id);
    }

    @CacheEvict(value = "products", allEntries = true)
    public Product addProduct(ProductDto productDto) {
        Product product = new Product();
        mapDtoToProduct(productDto, product);
        return productRepository.save(product);
    }

    @CacheEvict(value = "products", allEntries = true)
    public Product updateProduct(Long id, ProductDto productDto) {
        Optional<Product> existingProductOpt = productRepository.findById(id);

        if (existingProductOpt.isPresent()) {
            Product existingProduct = existingProductOpt.get();
            mapDtoToProduct(productDto, existingProduct);
            return productRepository.save(existingProduct);
        }
        return null; // Or throw an exception
    }

    @CacheEvict(value = "products", allEntries = true)
    public void deleteProduct(Long id) {
        productRepository.deleteById(id);
    }

    // Helper method to keep code DRY and ensure ALL fields are mapped
    private void mapDtoToProduct(ProductDto dto, Product product) {
        product.setName(dto.getName());
        product.setDescription(dto.getDescription());
        product.setPrice(dto.getPrice());
        product.setStockQuantity(dto.getStockQuantity());
        product.setCategory(dto.getCategory());

        // Images
        product.setImageUrl(dto.getImageUrl());
        product.setImage2Url(dto.getImage2Url());
        product.setImage3Url(dto.getImage3Url());
        product.setImage4Url(dto.getImage4Url());

        // Features & Specs
        product.setKeyFeatures(dto.getKeyFeatures());
        product.setSpecifications(dto.getSpecifications());
    }
}