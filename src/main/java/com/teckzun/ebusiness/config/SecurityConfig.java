package com.teckzun.ebusiness.config;

import com.teckzun.ebusiness.service.CustomUserDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity // CRITICAL: This enables our @PreAuthorize("hasRole('ADMIN')") annotations in
                      // the controllers
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final CustomUserDetailsService customUserDetailsService;
    private final PasswordEncoder passwordEncoder;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
            CustomUserDetailsService customUserDetailsService,
            PasswordEncoder passwordEncoder) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.customUserDetailsService = customUserDetailsService;
        this.passwordEncoder = passwordEncoder;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource())) // Link to the Global CORS config
                                                                                   // below
                .csrf(csrf -> csrf.disable()) 
                .authorizeHttpRequests(auth -> {
                    // 1. Allow all OPTIONS (Preflight) requests
                    auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();

                    // 2. Allow public access to all order endpoints (POST, GET, PUT)
                    // We permit the whole /api/orders path to avoid any 403 errors
                    auth.requestMatchers("/api/orders", "/api/orders/**").permitAll();

                    // 3. Public API endpoints
                    auth.requestMatchers("/api/auth/**").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/products/**").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/categories/**").permitAll();

                    // 4. Static Resources
                    auth.requestMatchers(
                            "/", "/index.html", "/login.html", "/register.html", 
                            "/my-orders.html", "/order-details.html", "/product-details.html",
                            "/products.html", "/gallery.html", "/testimonials.html", 
                            "/about.html", "/contact.html", "/video-bg.html",
                            "/css/**", "/js/**", "/images/**", "/assets/**", "/uploads/**",
                            "/Admin/**", "/*.js", "/*.css", "/*.html"
                    ).permitAll();

                    // 5. Secure everything else
                    auth.anyRequest().authenticated();
                })
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    // ==========================================
    // BULLETPROOF GLOBAL CORS CONFIGURATION
    // ==========================================
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        // Use patterns instead of origins for Spring Boot 3 compatibility
        configuration.setAllowedOriginPatterns(List.of("*"));

        // Allow all standard API methods required by REST
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));

        // Explicitly allow ALL headers (Crucial for the JWT 'Authorization' header and
        // Content-Type)
        configuration.setAllowedHeaders(List.of("*"));

        // Expose headers so the frontend fetch API can read them if necessary
        configuration.setExposedHeaders(List.of("*"));

        // Allow credentials (can be set to false if you are strictly using stateless
        // JWT without cookies)
        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        // Apply this rule to ALL endpoints
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(customUserDetailsService);
        // Uses the passwordEncoder injected from AppConfig
        authProvider.setPasswordEncoder(passwordEncoder);
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}