package com.teckzun.ebusiness;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.teckzun.ebusiness.model.User;
import com.teckzun.ebusiness.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import com.fasterxml.jackson.databind.SerializationFeature;

@SpringBootApplication
public class EBusinessApplication {

    public static void main(String[] args) {
        SpringApplication.run(EBusinessApplication.class, args);
    }

    // 1. FIX: Explicitly provide the ObjectMapper bean to resolve missing
    // dependency & date errors
    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper objectMapper = new ObjectMapper();
        // Register the JavaTimeModule to handle Java 8 dates (LocalDate, LocalDateTime)
        objectMapper.registerModule(new JavaTimeModule());
        // Disable timestamps to return proper ISO string dates to frontend
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return objectMapper;
    }

    // 2. FEATURE: Auto-create or Update the Admin User on startup (credentials from env vars)
    @Bean
    public CommandLineRunner createAdminUser(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.email:}") String adminEmail,
            @Value("${app.admin.password:}") String adminPassword) {
        return args -> {
            if (adminEmail == null || adminEmail.isBlank() || adminPassword == null || adminPassword.isBlank()) {
                return;
            }

            User admin = userRepository.findByEmail(adminEmail).orElse(new User());
            admin.setEmail(adminEmail);
            admin.setFullName("Super Admin");
            admin.setPhoneNumber("000-000-0000");
            admin.setPassword(passwordEncoder.encode(adminPassword));
            admin.setRoles(new HashSet<>(Collections.singletonList("ROLE_ADMIN")));
            admin.setEnabled(true);

            userRepository.save(admin);
            System.out.println("ADMIN ACCOUNT CONFIGURED FOR: " + adminEmail);
        };
    }

    // 3. FIX: Force MySQL to convert image columns to LONGTEXT
    @Bean
    public CommandLineRunner updateTableSchema(org.springframework.jdbc.core.JdbcTemplate jdbcTemplate) {
        return args -> {
            try {
                jdbcTemplate.execute("ALTER TABLE products MODIFY image_url LONGTEXT");
                jdbcTemplate.execute("ALTER TABLE products MODIFY image2url LONGTEXT");
                jdbcTemplate.execute("ALTER TABLE products MODIFY image3url LONGTEXT");
                jdbcTemplate.execute("ALTER TABLE products MODIFY image4url LONGTEXT");
                jdbcTemplate.execute("ALTER TABLE orders MODIFY product_image_url LONGTEXT");
                System.out.println("Successfully ensured image columns are LONGTEXT.");
            } catch (Exception e) {
                System.out.println("Note: " + e.getMessage());
            }
        };
    }
}