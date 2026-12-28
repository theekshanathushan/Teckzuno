package com.teckzun.ebusiness.controller;

import com.teckzun.ebusiness.config.JwtUtils;
import com.teckzun.ebusiness.dto.JwtResponse;
import com.teckzun.ebusiness.dto.LoginDto;
import com.teckzun.ebusiness.dto.UserRegistrationDto;
import com.teckzun.ebusiness.model.User;
import com.teckzun.ebusiness.repository.UserRepository;
import com.teckzun.ebusiness.service.CustomUserDetailsService;
import com.teckzun.ebusiness.service.UserService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final AuthenticationManager authenticationManager;
    private final UserService userService;
    private final JwtUtils jwtUtils;
    private final UserRepository userRepository;
    private final CustomUserDetailsService customUserDetailsService; // Added to manually load user for Google Auth

    public AuthController(AuthenticationManager authenticationManager,
                          UserService userService,
                          JwtUtils jwtUtils,
                          UserRepository userRepository,
                          CustomUserDetailsService customUserDetailsService) {
        this.authenticationManager = authenticationManager;
        this.userService = userService;
        this.jwtUtils = jwtUtils;
        this.userRepository = userRepository;
        this.customUserDetailsService = customUserDetailsService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(@Valid @RequestBody LoginDto loginDto) {
        // 1. Authenticate the user with email and password
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginDto.getEmail(), loginDto.getPassword())
        );

        // 2. Set the authentication in the security context
        SecurityContextHolder.getContext().setAuthentication(authentication);

        // 3. Fetch the actual User entity from the database FIRST to safely grab their ID
        User user = userRepository.findByEmail(loginDto.getEmail())
                .orElseThrow(() -> new RuntimeException("Error: User not found in database."));

        // 4. Get User Details
        UserDetails userDetails = (UserDetails) authentication.getPrincipal();

        // 5. Inject the User ID into the JWT Token extra claims so the frontend can securely read it
        Map<String, Object> extraClaims = new HashMap<>();
        extraClaims.put("userId", user.getId());

        // Generate Token including the ID
        String jwt = jwtUtils.generateToken(extraClaims, userDetails);

        // 6. Extract Roles (This is the part for Admin redirection)
        List<String> roles = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList());

        // 7. Return Token, ID, Email, AND Roles all together
        return ResponseEntity.ok(new JwtResponse(jwt, user.getId(), user.getEmail(), roles));
    }

    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@Valid @RequestBody UserRegistrationDto registrationDto) {
        if (userService.existsByEmail(registrationDto.getEmail())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Error: Email is already taken!"));
        }

        userService.save(registrationDto);
        return ResponseEntity.ok(Map.of("message", "User registered successfully!"));
    }

    // ==========================================
    // GOOGLE AUTHENTICATION ENDPOINT
    // ==========================================
    @PostMapping("/google")
    public ResponseEntity<?> authenticateGoogleUser(@RequestBody Map<String, String> body) {
        String token = body.get("token");

        if (token == null || token.isEmpty()) {
            return ResponseEntity.badRequest().body("Error: Google token is missing.");
        }

        try {
            // 1. Send the token to Google's API to securely verify it and get the user's profile info
            RestTemplate restTemplate = new RestTemplate();
            String googleUserInfoUrl = "https://www.googleapis.com/oauth2/v3/userinfo?access_token=" + token;

            ResponseEntity<Map> response = restTemplate.getForEntity(googleUserInfoUrl, Map.class);

            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                return ResponseEntity.badRequest().body("Error: Invalid Google token.");
            }

            Map<String, Object> userInfo = response.getBody();
            String email = (String) userInfo.get("email");
            String name = (String) userInfo.get("name");
            Object emailVerifiedObj = userInfo.get("email_verified");
            boolean emailVerified = Boolean.TRUE.equals(emailVerifiedObj)
                    || "true".equalsIgnoreCase(String.valueOf(emailVerifiedObj));

            if (email == null || !emailVerified) {
                return ResponseEntity.badRequest()
                        .body(Map.of("message", "Error: Verified email not found in Google profile."));
            }

            // 2. Check if this user already exists in our database
            User user = userRepository.findByEmail(email).orElse(null);

            if (user == null) {
                // 3. Auto-Register the new Google user
                UserRegistrationDto regDto = new UserRegistrationDto();
                regDto.setFullName(name != null && !name.isBlank() ? name : email);
                regDto.setEmail(email);
                regDto.setPhoneNumber("");

                // Set a highly secure, random password since they sign in via Google
                regDto.setPassword(UUID.randomUUID().toString());

                userService.save(regDto);

                // Fetch the newly created user to get their generated ID
                user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("Failed to save Google user"));
            }

            if (!user.isEnabled()) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "Account is disabled. Please contact support."));
            }

            // 4. Manually load UserDetails and bypass standard password authentication
            UserDetails userDetails = customUserDetailsService.loadUserByUsername(user.getEmail());
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

            SecurityContextHolder.getContext().setAuthentication(authentication);

            // 5. Generate JWT Token for the frontend
            Map<String, Object> extraClaims = new HashMap<>();
            extraClaims.put("userId", user.getId());
            String jwt = jwtUtils.generateToken(extraClaims, userDetails);

            // 6. Extract Roles
            List<String> roles = userDetails.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .collect(Collectors.toList());

            // 7. Return identical response structure to standard login
            return ResponseEntity.ok(new JwtResponse(jwt, user.getId(), user.getEmail(), roles));

        } catch (Exception e) {
            log.warn("Google authentication failed: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of("message", "Google authentication failed."));
        }
    }
}