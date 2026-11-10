package kz.iitu.library.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.web.WebAttributes;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Lab 10: our own login page instead of the generated one. Only GET is ours —
 * POST /login is handled by UsernamePasswordAuthenticationFilter before any controller runs.
 */
@Controller
public class LoginController {

    @GetMapping("/login")
    public String login(@RequestParam(required = false) String error,
                        HttpServletRequest request,
                        Model model) {
        if (error != null) {
            model.addAttribute("errorMessage", messageFor(request.getSession(false)));
        }
        return "login";
    }

    /**
     * A wrong username and a wrong password give the same text: telling them apart would let anyone
     * find out which accounts exist. A disabled account is named only after a correct password.
     */
    private static String messageFor(HttpSession session) {
        Object failure = session == null ? null : session.getAttribute(WebAttributes.AUTHENTICATION_EXCEPTION);
        if (failure instanceof DisabledException) {
            return "This account is disabled. Ask an administrator to enable it.";
        }
        if (failure instanceof LockedException) {
            return "This account is locked.";
        }
        return "Invalid username or password.";
    }
}
