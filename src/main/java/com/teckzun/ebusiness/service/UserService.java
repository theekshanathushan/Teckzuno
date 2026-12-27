package com.teckzun.ebusiness.service;

import com.teckzun.ebusiness.dto.UserRegistrationDto;
import com.teckzun.ebusiness.model.User;
import com.teckzun.ebusiness.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    // Best Practice: Constructor Injection
    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // ==========================================
    // 1. CREATE: Register a new user
    // ==========================================
    @Transactional
    public User save(UserRegistrationDto registrationDto) {
        if (userRepository.existsByEmail(registrationDto.getEmail())) {
            throw new RuntimeException("Email is already in use!");
        }

        User user = new User();
        user.setFullName(registrationDto.getFullName());
        user.setEmail(registrationDto.getEmail());
        user.setPhoneNumber(registrationDto.getPhoneNumber());

        // Securely hash the password
        user.setPassword(passwordEncoder.encode(registrationDto.getPassword()));

        // Assign default role. (Change to "ROLE_ADMIN" only if manually creating an admin)
        user.setRoles(Collections.singleton("ROLE_USER"));
        user.setEnabled(true);

        return userRepository.save(user);
    }

    // ==========================================
    // 2. READ: Fetch users/customers
    // ==========================================
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(email);
    }

    public Optional<User> getUserById(Long id) {
        return userRepository.findById(id);
    }

    // Returns ONLY customers (filters out ADMIN accounts so admins can't delete each other by accident)
    public List<User> getAllCustomers() {
        return userRepository.findAll().stream()
                .filter(user -> user.getRoles().contains("ROLE_USER"))
                .collect(Collectors.toList());
    }

    // ==========================================
    // 3. UPDATE: Modify user details & status
    // ==========================================
    @Transactional
    public Optional<User> updateCustomer(Long id, String fullName, String phoneNumber, String rawPassword) {
        return userRepository.findById(id).map(user -> {
            if (fullName != null && !fullName.trim().isEmpty()) {
                user.setFullName(fullName);
            }
            if (phoneNumber != null && !phoneNumber.trim().isEmpty()) {
                user.setPhoneNumber(phoneNumber);
            }
            if (rawPassword != null && !rawPassword.trim().isEmpty()) {
                user.setPassword(passwordEncoder.encode(rawPassword));
            }
            return userRepository.save(user);
        });
    }

    @Transactional
    public boolean toggleUserStatus(Long id) {
        return userRepository.findById(id).map(user -> {
            user.setEnabled(!user.isEnabled());
            userRepository.save(user);
            return true;
        }).orElse(false);
    }

    // ==========================================
    // 4. DELETE: Remove user account
    // ==========================================
    @Transactional
    public boolean deleteUser(Long id) {
        if (userRepository.existsById(id)) {
            userRepository.deleteById(id);
            return true;
        }
        return false;
    }
}