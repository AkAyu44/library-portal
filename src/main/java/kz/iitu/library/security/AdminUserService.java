package kz.iitu.library.security;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Lab 10, task 3: the administrator area. The URL rule /admin/** already demands ADMIN;
 * @PreAuthorize on the class repeats it here, so any other caller of this service is checked as well.
 */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserService {

    private final AppUserRepository users;
    private final RememberMeTokens tokens;

    public AdminUserService(AppUserRepository users, RememberMeTokens tokens) {
        this.users = users;
        this.tokens = tokens;
    }

    @Transactional(readOnly = true)
    public List<AppUser> users() {
        return users.findAllByOrderByIdAsc();
    }

    /**
     * Task 2.4: enabled = false. The next login of that user fails with DisabledException, and so does
     * a remember-me cookie; the remembered browsers are signed out at once. An administrator cannot
     * disable themself — that would lock the last way back in.
     */
    @Transactional
    public AppUser setEnabled(long id, boolean enabled, String currentUsername) {
        AppUser user = users.findById(id).orElseThrow(() -> new IllegalArgumentException("No user " + id));
        if (!enabled && user.getUsername().equals(currentUsername)) {
            throw new IllegalArgumentException("You cannot disable your own account");
        }
        user.setEnabled(enabled);
        if (!enabled) {
            tokens.revoke(user.getUsername());
        }
        return user;
    }

    public void revokeRememberMe(String username) {
        tokens.revoke(username);
    }
}
