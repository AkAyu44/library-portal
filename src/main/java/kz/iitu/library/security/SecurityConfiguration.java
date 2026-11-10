package kz.iitu.library.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.rememberme.JdbcTokenRepositoryImpl;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

import javax.sql.DataSource;
import java.time.Duration;

/**
 * Lab 10: the security subsystem of Library Portal.
 * <p>
 * Task 1 — our own SecurityFilterChain instead of the generated defaults.
 * Task 2 — users come from the database (DatabaseUserDetailsService) and every password is a BCrypt hash.
 * Task 3 — three levels: anonymous, USER, ADMIN; the same rule is repeated on the service by @PreAuthorize.
 * Task 4 — CSRF protection is on by default and is left on: Thymeleaf puts the token into every POST form.
 * Variant 7 — remember-me with a persistent token table (persistent_logins, V7 migration).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfiguration {

    /** Variant 7: how long a remembered browser stays signed in without a password. */
    public static final Duration REMEMBER_ME_VALIDITY = Duration.ofDays(14);
    public static final String REMEMBER_ME_COOKIE = "remember-me";

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http,
                                    UserDetailsService users,
                                    PersistentTokenRepository rememberMeTokens) throws Exception {
        http
            // rules are checked top-down and the first match wins: specific first, denyAll() last
            .authorizeHttpRequests(auth -> auth
                // anonymous: the start page, the login page, static resources, the error page
                .requestMatchers("/", "/index.html", "/login", "/error", "/favicon.ico",
                        "/css/**", "/js/**", "/img/**").permitAll()
                // the security workbench and "who am I" answer anonymous visitors too
                .requestMatchers("/security", "/api/lab10/me", "/actuator/health").permitAll()
                // the catalogue: reading for users, creating/editing/deleting for administrators
                .requestMatchers("/books/new").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/books/**").hasAnyRole("USER", "ADMIN")
                .requestMatchers("/books/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/books/**").hasAnyRole("USER", "ADMIN")
                .requestMatchers("/api/books/**").hasRole("ADMIN")
                // the administrator area and the management endpoints of lab 3
                .requestMatchers("/admin/**", "/actuator/**").hasRole("ADMIN")
                // the demonstrations of labs 1–10 for any signed-in user
                .requestMatchers("/api/**", "/transactions/**", "/console.html",
                        "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").hasAnyRole("USER", "ADMIN")
                // an endpoint nobody wrote a rule for is closed, not open
                .anyRequest().denyAll())
            .formLogin(form -> form
                .loginPage("/login")                 // our own template (LoginController)
                .permitAll())
            .rememberMe(remember -> remember         // variant 7
                .tokenRepository(rememberMeTokens)
                .userDetailsService(users)
                .rememberMeCookieName(REMEMBER_ME_COOKIE)
                .tokenValiditySeconds((int) REMEMBER_ME_VALIDITY.toSeconds()))
            .logout(logout -> logout
                .logoutSuccessUrl("/login?logout"))  // POST /logout; also deletes the remember-me row
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint(entryPoint()));
        // csrf(): not mentioned, so it stays on with the defaults (session-stored token,
        // checked on POST, PUT, PATCH and DELETE)
        return http.build();
    }

    /**
     * Who is not signed in: a person in a browser is sent to the login page (302), a program calling
     * the REST API gets 401 — a redirect to an HTML form means nothing to a JSON client.
     */
    private static AuthenticationEntryPoint entryPoint() {
        AuthenticationEntryPoint loginPage = new LoginUrlAuthenticationEntryPoint("/login");
        AuthenticationEntryPoint unauthorized = new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
        return (request, response, exception) -> {
            boolean api = request.getRequestURI().startsWith(request.getContextPath() + "/api/");
            (api ? unauthorized : loginPage).commence(request, response, exception);
        };
    }

    /** Task 2: answers «is this the right password?» — BCrypt with a random salt, cost factor 10. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Variant 7: remember-me tokens live in persistent_logins (created by Flyway, V7). */
    @Bean
    PersistentTokenRepository rememberMeTokenRepository(DataSource dataSource) {
        JdbcTokenRepositoryImpl repository = new JdbcTokenRepositoryImpl();
        repository.setDataSource(dataSource);
        return repository;
    }
}
