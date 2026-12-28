package com.teckzun.ebusiness.controller;

import com.teckzun.ebusiness.dto.PageResponse;
import com.teckzun.ebusiness.dto.UserRegistrationDto;
import com.teckzun.ebusiness.dto.UserResponseDto;
import com.teckzun.ebusiness.model.User;
import com.teckzun.ebusiness.repository.UserRepository;
import com.teckzun.ebusiness.service.UserService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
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

    private boolean isAdminAccount(User user) {
        return user.getRoles() != null && user.getRoles().contains("ROLE_ADMIN");
    }

    // 1. READ: List all customers (Users with ROLE_USER)
    @GetMapping
    public List<UserResponseDto> getAllCustomers() {
        return userRepository.findAll().stream()
                .filter(user -> user.getRoles() != null && user.getRoles().contains("ROLE_USER"))
                .map(UserResponseDto::from)
                .collect(Collectors.toList());
    }

    // 1.5 READ: Paginated & searchable customer list
    @GetMapping("/paged")
    public PageResponse<UserResponseDto> getPagedCustomers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.from(userRepository.searchCustomers(search, pageable).map(UserResponseDto::from));
    }

    // 2. READ: Get specific customer details
    @GetMapping("/{id}")
    public ResponseEntity<UserResponseDto> getCustomerById(@PathVariable Long id) {
        return userRepository.findById(id)
                .map(UserResponseDto::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // 3. CREATE: Register a new customer account
    @PostMapping
    public ResponseEntity<?> createCustomer(@Valid @RequestBody UserRegistrationDto registrationDto) {
        if (userService.existsByEmail(registrationDto.getEmail())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Email already exists"));
        }
        return ResponseEntity.ok(UserResponseDto.from(userService.save(registrationDto)));
    }

    // 4. UPDATE: Modify customer details (Name, Phone, Password)
    @PutMapping("/{id}")
    public ResponseEntity<?> updateCustomer(@PathVariable Long id, @RequestBody Map<String, String> updates) {
        return userRepository.findById(id).<ResponseEntity<?>>map(user -> {
            if (isAdminAccount(user)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "Admin accounts cannot be modified via customer management."));
            }
            if (updates.containsKey("fullName")) {
                user.setFullName(updates.get("fullName"));
            }
            if (updates.containsKey("phoneNumber")) {
                user.setPhoneNumber(updates.get("phoneNumber"));
            }
            if (updates.containsKey("password") && updates.get("password") != null && !updates.get("password").isEmpty()) {
                if (updates.get("password").length() < 6) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("message", "Password must be at least 6 characters."));
                }
                user.setPassword(passwordEncoder.encode(updates.get("password")));
            }
            User saved = userRepository.save(user);
            return ResponseEntity.ok(UserResponseDto.from(saved));
        }).orElse(ResponseEntity.notFound().build());
    }

    // 5. UPDATE: Toggle account status (Enable/Disable Access)
    @PatchMapping("/{id}/status")
    public ResponseEntity<?> toggleStatus(@PathVariable Long id) {
        return userRepository.findById(id).<ResponseEntity<?>>map(user -> {
            if (isAdminAccount(user)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "Admin accounts cannot be disabled via customer management."));
            }
            user.setEnabled(!user.isEnabled());
            userRepository.save(user);
            return ResponseEntity.ok(UserResponseDto.from(user));
        }).orElse(ResponseEntity.notFound().build());
    }

    // 6. DELETE: Remove a customer account completely
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteCustomer(@PathVariable Long id) {
        return userRepository.findById(id).<ResponseEntity<?>>map(user -> {
            if (isAdminAccount(user)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "Admin accounts cannot be deleted via customer management."));
            }
            userRepository.deleteById(id);
            return ResponseEntity.ok().build();
        }).orElse(ResponseEntity.notFound().build());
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