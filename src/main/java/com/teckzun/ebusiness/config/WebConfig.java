package com.teckzun.ebusiness.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    // The addResourceHandlers for /uploads/ is removed as images are now stored in the DB.

    // ==========================================
    // ADDED: Global CORS Configuration
    // ==========================================
    // This allows your frontend (e.g., VS Code Live Server on port 5500)
    // to talk to your Spring Boot backend API without the browser blocking it.
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**") // Apply this rule to ALL endpoints in the backend
                .allowedOriginPatterns("*") // Allow ANY frontend origin/port to connect
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS") // Allow all standard API methods
                .allowedHeaders("*") // Allow all headers (like Authorization for your JWT token)
                .allowCredentials(false); // Set to false because we are using a wildcard "*" origin
    }
}