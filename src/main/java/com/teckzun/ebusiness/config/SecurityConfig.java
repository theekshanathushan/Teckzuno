package com.teckzun.ebusiness.config;

import com.teckzun.ebusiness.service.CustomUserDetailsService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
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
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final CustomUserDetailsService customUserDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final ObjectProvider<AuthRateLimitingFilter> authRateLimitingFilterProvider;

    @Value("${app.cors.allowedOrigins:http://localhost:8080,http://127.0.0.1:8080,http://localhost:5500,http://127.0.0.1:5500}")
    private String allowedOrigins;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
            CustomUserDetailsService customUserDetailsService,
            PasswordEncoder passwordEncoder,
            ObjectProvider<AuthRateLimitingFilter> authRateLimitingFilterProvider) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.customUserDetailsService = customUserDetailsService;
        this.passwordEncoder = passwordEncoder;
        this.authRateLimitingFilterProvider = authRateLimitingFilterProvider;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf.disable())
                .headers(headers -> headers
                        .contentTypeOptions(opt -> {})
                        .frameOptions(frame -> frame.deny())
                        .referrerPolicy(ref -> ref.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                )
                .authorizeHttpRequests(auth -> {
                    // 1. Allow all OPTIONS (Preflight) requests
                    auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();

                    // 2. Public API endpoints (orders require authentication)
                    auth.requestMatchers("/api/auth/**").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/products", "/api/products/**").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/categories", "/api/categories/**").permitAll();

                    // 2.5 Admin-only API endpoints enforced at HTTP filter layer (defense-in-depth)
                    auth.requestMatchers("/api/admin/**").hasRole("ADMIN");
                    auth.requestMatchers(HttpMethod.POST, "/api/products", "/api/products/**").hasRole("ADMIN");
                    auth.requestMatchers(HttpMethod.PUT, "/api/products/**").hasRole("ADMIN");
                    auth.requestMatchers(HttpMethod.DELETE, "/api/products/**").hasRole("ADMIN");
                    auth.requestMatchers(HttpMethod.POST, "/api/categories", "/api/categories/**").hasRole("ADMIN");
                    auth.requestMatchers(HttpMethod.PUT, "/api/categories/**").hasRole("ADMIN");
                    auth.requestMatchers(HttpMethod.DELETE, "/api/categories/**").hasRole("ADMIN");

                    // 3. Actuator health check is public; all other actuator endpoints require ADMIN
                    auth.requestMatchers("/actuator/health").permitAll();
                    auth.requestMatchers("/actuator/**").hasRole("ADMIN");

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

        AuthRateLimitingFilter rateLimitFilter = authRateLimitingFilterProvider.getIfAvailable();
        if (rateLimitFilter != null) {
            http.addFilterBefore(rateLimitFilter, JwtAuthenticationFilter.class);
        }

        return http.build();
    }

    // ==========================================
    // ENVIRONMENT-DRIVEN GLOBAL CORS CONFIGURATION
    // ==========================================
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());

        configuration.setAllowedOriginPatterns(origins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With", "Idempotency-Key"));
        configuration.setExposedHeaders(List.of("Content-Disposition"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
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