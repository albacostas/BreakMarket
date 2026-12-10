package com.albadiego.breakmarket.config;

import com.albadiego.breakmarket.security.RateLimitFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

/**
 * Configura el filtro de rate limiting y evita que Spring Boot lo registre
 * automáticamente como filtro de servlet: se inserta dentro de la cadena de
 * Spring Security, después de la autenticación JWT y antes de la autorización.
 */
@Configuration
public class RateLimitConfig {

    @Bean
    public RateLimitFilter rateLimitFilter(
            @Value("${app.rate-limit.read-per-minute:300}") int readPerMinute,
            @Value("${app.rate-limit.write-per-minute:100}") int writePerMinute,
            ObjectMapper objectMapper) {
        return new RateLimitFilter(readPerMinute, writePerMinute, objectMapper);
    }

    @Bean
    public FilterRegistrationBean<RateLimitFilter> rateLimitFilterRegistration(RateLimitFilter rateLimitFilter) {
        FilterRegistrationBean<RateLimitFilter> registration = new FilterRegistrationBean<>(rateLimitFilter);
        registration.setEnabled(false);
        return registration;
    }
}
