package kz.iitu.library.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lab 10, task 2.3: answers «who is this?» for the login form and for remember-me.
 * It returns the stored hash, never a password; DaoAuthenticationProvider then asks the
 * PasswordEncoder whether the typed password matches that hash.
 */
@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private static final String ROLE_PREFIX = "ROLE_";

    private final AppUserRepository users;

    public DatabaseUserDetailsService(AppUserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        AppUser u = users.findByUsername(username)
                // the message never reaches the browser: the provider turns it into the same
                // BadCredentialsException a wrong password gives (hideUserNotFoundExceptions)
                .orElseThrow(() -> new UsernameNotFoundException(username));
        return User.withUsername(u.getUsername())
                .password(u.getPasswordHash())
                .authorities(u.getRoles().stream()
                        .map(r -> ROLE_PREFIX + r)          // hasRole("ADMIN") looks for ROLE_ADMIN
                        .sorted()
                        .toArray(String[]::new))
                .disabled(!u.isEnabled())
                .build();
    }
}
