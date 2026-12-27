package com.teckzun.ebusiness.controller;

import com.teckzun.ebusiness.model.User;
import com.teckzun.ebusiness.repository.UserRepository;
import com.teckzun.ebusiness.dto.UserRegistrationDto;
import com.teckzun.ebusiness.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/customers")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCustomerController {

    private final UserRepository userRepository;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;

    public AdminCustomerController(UserRepository userRepository, UserService userService, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
    }

    // 1. READ: List all customers (Users with ROLE_USER)
    @GetMapping
    public List<User> getAllCustomers() {
        return userRepository.findAll().stream()
                .filter(user -> user.getRoles().contains("ROLE_USER"))
                .collect(Collectors.toList());
    }

    // 2. READ: Get specific customer details
    @GetMapping("/{id}")
    public ResponseEntity<User> getCustomerById(@PathVariable Long id) {
        return userRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // 3. CREATE: Register a new customer account
    @PostMapping
    public ResponseEntity<?> createCustomer(@RequestBody UserRegistrationDto registrationDto) {
        if (userService.existsByEmail(registrationDto.getEmail())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Email already exists"));
        }
        return ResponseEntity.ok(userService.save(registrationDto));
    }

    // 4. UPDATE: Modify customer details (Name, Phone, Password)
    @PutMapping("/{id}")
    public ResponseEntity<?> updateCustomer(@PathVariable Long id, @RequestBody Map<String, String> updates) {
        return userRepository.findById(id).map(user -> {
            if (updates.containsKey("fullName")) {
                user.setFullName(updates.get("fullName"));
            }
            if (updates.containsKey("phoneNumber")) {
                user.setPhoneNumber(updates.get("phoneNumber"));
            }
            if (updates.containsKey("password") && !updates.get("password").isEmpty()) {
                user.setPassword(passwordEncoder.encode(updates.get("password")));
            }
            userRepository.save(user);
            return ResponseEntity.ok(user);
        }).orElse(ResponseEntity.notFound().build());
    }

    // 5. UPDATE: Toggle account status (Enable/Disable Access)
    @PatchMapping("/{id}/status")
    public ResponseEntity<?> toggleStatus(@PathVariable Long id) {
        return userRepository.findById(id).map(user -> {
            user.setEnabled(!user.isEnabled());
            userRepository.save(user);
            return ResponseEntity.ok().build();
        }).orElse(ResponseEntity.notFound().build());
    }

    // 6. DELETE: Remove a customer account completely
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteCustomer(@PathVariable Long id) {
        if (userRepository.existsById(id)) {
            userRepository.deleteById(id);
            return ResponseEntity.ok().build();
        }
        return ResponseEntity.notFound().build();
    }

    // 7. READ: Get REAL Customer Activity Logs based on DB timestamps
    @GetMapping("/{id}/logs")
    public ResponseEntity<?> getCustomerLogs(@PathVariable Long id) {
        return userRepository.findById(id).map(user -> {
            List<Map<String, String>> logs = new ArrayList<>();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd hh:mm a");

            // Safely format dates (in case older users don't have timestamps yet)
            String createdDate = (user.getCreatedAt() != null) ? user.getCreatedAt().format(formatter) : "Unknown Time";
            String updatedDate = (user.getUpdatedAt() != null) ? user.getUpdatedAt().format(formatter) : "Unknown Time";

            // 1. Log: Account Creation
            logs.add(Map.of(
                    "date", createdDate,
                    "action", "Account Registered (" + user.getEmail() + ")",
                    "ip", "System"
            ));

            // 2. Log: Last Updated (Only show if it's different from creation, meaning they actually edited it)
            if (user.getUpdatedAt() != null && !updatedDate.equals(createdDate)) {
                logs.add(Map.of(
                        "date", updatedDate,
                        "action", "Profile Details or Password Updated",
                        "ip", "System"
                ));
            }

            // 3. Log: Current Account Status
            logs.add(Map.of(
                    "date", updatedDate,
                    "action", "Account Status Set To: " + (user.isEnabled() ? "ACTIVE" : "BANNED/DISABLED"),
                    "ip", "System"
            ));

            return ResponseEntity.ok(logs);

        }).orElse(ResponseEntity.notFound().build());
    }
}