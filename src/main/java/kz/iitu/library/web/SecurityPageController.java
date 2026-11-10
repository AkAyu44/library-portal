package kz.iitu.library.web;

import jakarta.servlet.http.HttpSession;
import kz.iitu.library.security.RememberMeTokens;
import kz.iitu.library.security.SecurityConfiguration;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

/**
 * Lab 10: the security workbench — the "convenient interface" of this lab. It shows who is looking,
 * how they were authenticated (form login or a remember-me cookie), the CSRF token of the session,
 * and runs the access matrix of task 3.4 and the CSRF experiment of task 4 from buttons.
 * Open to anonymous visitors on purpose: the anonymous column of the matrix is filled from here too.
 */
@Controller
public class SecurityPageController {

    private static final AuthenticationTrustResolver TRUST = new AuthenticationTrustResolverImpl();
    private static final int SHOWN_CHARS = 8;

    private final RememberMeTokens tokens;

    public SecurityPageController(RememberMeTokens tokens) {
        this.tokens = tokens;
    }

    @GetMapping("/security")
    public String workbench(@CookieValue(name = SecurityConfiguration.REMEMBER_ME_COOKIE, required = false)
                            String rememberMeCookie,
                            HttpSession session,
                            Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean anonymous = auth == null || TRUST.isAnonymous(auth);
        model.addAttribute("anonymous", anonymous);
        model.addAttribute("authType", auth == null ? "none" : auth.getClass().getSimpleName());
        model.addAttribute("rememberedLogin", auth != null && TRUST.isRememberMe(auth));
        model.addAttribute("authorities", auth == null ? List.of()
                : auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList());
        model.addAttribute("sessionId", shorten(session.getId()));
        model.addAttribute("cookieSeries", seriesOf(rememberMeCookie));
        model.addAttribute("validityDays", SecurityConfiguration.REMEMBER_ME_VALIDITY.toDays());
        model.addAttribute("myTokens", anonymous ? List.of() : tokens.of(auth.getName()));
        return "security/workbench";
    }

    /** The cookie value is Base64("series:token"); only the start of the series is shown. */
    private static String seriesOf(String cookie) {
        if (cookie == null || cookie.isBlank()) {
            return null;
        }
        try {
            String decoded = new String(Base64.getDecoder().decode(cookie), StandardCharsets.UTF_8);
            return shorten(decoded.split(":", 2)[0]);
        } catch (IllegalArgumentException ex) {
            return "(not a valid remember-me cookie)";
        }
    }

    private static String shorten(String value) {
        return value.length() > SHOWN_CHARS ? value.substring(0, SHOWN_CHARS) + "…" : value;
    }
}
