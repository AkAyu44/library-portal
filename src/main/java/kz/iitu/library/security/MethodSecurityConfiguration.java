package kz.iitu.library.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/**
 * Lab 10, task 3.2: switches on @PreAuthorize. The rule then travels with the service method,
 * so a second controller (or a scheduled job, or a self-invoking bulk method) cannot skip it.
 */
@Configuration
@EnableMethodSecurity
public class MethodSecurityConfiguration { }
