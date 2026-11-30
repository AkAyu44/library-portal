package kz.iitu.library.perf;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Lab 13, task 4: the explicit permission for /api/slow, in its own chain that is registered only in the "perf"
 * profile. The handout says "remove that permission before you merge"; this way it cannot reach the merged
 * application, because without the profile the rule does not exist and the main chain answers 401.
 */
@Configuration(proxyBeanMethods = false)
@Profile("perf")
class PerfSecurity {

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    SecurityFilterChain slowChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/slow")
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .csrf(csrf -> csrf.disable());          // a load generator sends no session and no token; GET only
        return http.build();
    }
}
