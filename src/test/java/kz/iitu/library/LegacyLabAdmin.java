package kz.iitu.library;

import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Lab 10: the tests of labs 1–9 check transactions, queries and status codes, not security.
 * Since lab 10 every URL is closed, so they run as a signed-in administrator, and every MockMvc
 * request carries a CSRF token (LegacyLabsSecurity). Lab10SecurityTests checks the refusals themselves.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@WithMockUser(username = "admin", roles = {"USER", "ADMIN"})
@Import(LegacyLabsSecurity.class)
public @interface LegacyLabAdmin { }
