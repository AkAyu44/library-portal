package kz.iitu.library.web;

import kz.iitu.library.security.AdminUserService;
import kz.iitu.library.security.AppUser;
import kz.iitu.library.security.RememberMeTokens;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Lab 10, task 3.1: the administrator area — one page listing the users of app_user.
 * Protected twice: by the URL rule /admin/** → hasRole("ADMIN") and by @PreAuthorize on AdminUserService.
 */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final AdminUserService admin;
    private final RememberMeTokens tokens;

    public AdminController(AdminUserService admin, RememberMeTokens tokens) {
        this.admin = admin;
        this.tokens = tokens;
    }

    @GetMapping
    public String users(Model model) {
        model.addAttribute("users", admin.users());
        model.addAttribute("tokens", tokens.all());
        return "admin/users";
    }

    /** Task 2.4: what happens when enabled = false — try it here, then sign in as that user. */
    @PostMapping("/users/{id}/enabled")
    public String setEnabled(@PathVariable long id,
                             @RequestParam boolean enabled,
                             Authentication authentication,
                             RedirectAttributes redirect) {
        try {
            AppUser user = admin.setEnabled(id, enabled, authentication.getName());
            redirect.addFlashAttribute("message",
                    user.getUsername() + (enabled ? " is enabled" : " is disabled; its remember-me tokens were revoked"));
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin";
    }

    /** Variant 7: sign every remembered browser of a user out. */
    @PostMapping("/users/{username}/remember-me/revoke")
    public String revoke(@PathVariable String username, RedirectAttributes redirect) {
        admin.revokeRememberMe(username);
        redirect.addFlashAttribute("message", "Remember-me tokens of " + username + " were deleted");
        return "redirect:/admin";
    }
}
