package com.teckzun.ebusiness.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC configuration. CORS is managed centrally in {@link SecurityConfig}.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {
}