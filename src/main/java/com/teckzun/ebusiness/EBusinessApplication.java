package com.teckzun.ebusiness;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.teckzun.ebusiness.model.User;
import com.teckzun.ebusiness.repository.UserRepository;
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

    // 2. FEATURE: Auto-create or Update the Special Admin User on startup
    @Bean
    public CommandLineRunner createAdminUser(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            // Define your SPECIAL Admin Credentials here
            String adminEmail = "admin2@gmail.com";
            String adminPassword = "Hansaka@1998";

            // Find the user if they exist, or create a new one if they don't
            User admin = userRepository.findByEmail(adminEmail).orElse(new User());

            // Forcefully set or update the Admin details
            admin.setEmail(adminEmail);
            admin.setFullName("Super Admin");
            admin.setPhoneNumber("000-000-0000");

            // IMPORTANT: Encode the password so login works with BCrypt
            admin.setPassword(passwordEncoder.encode(adminPassword));

            // Forcefully overwrite roles to ensure they have ROLE_ADMIN
            admin.setRoles(new HashSet<>(Collections.singletonList("ROLE_ADMIN")));
            admin.setEnabled(true);

            // Save (or update) to Database
            userRepository.save(admin);

            System.out.println("------------------------------------------------");
            System.out.println("ADMIN ACCOUNT CONFIGURED SUCCESSFULLY");
            System.out.println("Email: " + adminEmail);
            System.out.println("Password: " + adminPassword);
            System.out.println("Role: ROLE_ADMIN");
            System.out.println("------------------------------------------------");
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
                System.out.println("Successfully forcefully updated image columns to LONGTEXT.");
            } catch (Exception e) {
                System.out.println("Note: " + e.getMessage());
            }
        };
    }
}