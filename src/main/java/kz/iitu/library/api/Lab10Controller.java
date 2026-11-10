package kz.iitu.library.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import kz.iitu.library.service.BookService;
import kz.iitu.library.transaction.LabReport;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lab 10: JSON views of the security state, for the static pages and the API console. */
@RestController
@RequestMapping("/api/lab10")
@Tag(name = "Lab 10 · Security")
public class Lab10Controller {

    private static final AuthenticationTrustResolver TRUST = new AuthenticationTrustResolverImpl();

    private final BookService books;

    public Lab10Controller(BookService books) {
        this.books = books;
    }

    /**
     * Who am I, and the CSRF token of this session. The static pages (index.html, console.html) have
     * no Thymeleaf to put the token into a form, so they read it here and send it in the X-CSRF-TOKEN
     * header. Another site cannot read this response: the browser's same-origin policy hides it.
     */
    @Operation(summary = "Lab 10: the current user, how they signed in, and the CSRF token")
    @GetMapping("/me")
    public Map<String, Object> me(CsrfToken csrf) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean anonymous = auth == null || TRUST.isAnonymous(auth);
        Map<String, Object> me = new LinkedHashMap<>();
        me.put("authenticated", !anonymous);
        me.put("username", anonymous ? null : auth.getName());
        me.put("authorities", anonymous ? List.of() : auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).sorted().toList());
        me.put("authentication", auth == null ? null : auth.getClass().getSimpleName());
        me.put("rememberMe", auth != null && TRUST.isRememberMe(auth));
        me.put("csrf", Map.of("headerName", csrf.getHeaderName(),
                "parameterName", csrf.getParameterName(),
                "token", csrf.getToken()));
        return me;
    }

    /**
     * Task 3.2: "a second controller could reach the same service". This endpoint lives under /api/**,
     * where the URL rule lets any USER in — and it calls BookService.delete. Only @PreAuthorize on the
     * service stops a USER here. The exception is caught to show the decision as a report; without the
     * catch it would reach ExceptionTranslationFilter and become the usual 403.
     */
    @Operation(summary = "Lab 10, task 3.2: a URL rule lets you in, the method rule decides")
    @PostMapping("/method-security")
    public LabReport methodSecurity(@RequestParam(defaultValue = "999999") long bookId) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        List<String> steps = new ArrayList<>();
        steps.add("URL rule: POST /api/lab10/method-security matched \"/api/**\" → hasAnyRole(USER, ADMIN) → passed for "
                + auth.getName() + " " + auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList());
        String verdict;
        try {
            boolean deleted = books.delete(bookId);
            steps.add("BookService.delete(" + bookId + "): @PreAuthorize(\"hasRole('ADMIN')\") → granted");
            steps.add(deleted ? "book " + bookId + " was deleted" : "book " + bookId + " does not exist — nothing deleted");
            verdict = "ALLOWED by the method rule";
        } catch (AccessDeniedException ex) {
            steps.add("BookService.delete(" + bookId + "): @PreAuthorize(\"hasRole('ADMIN')\") → "
                    + ex.getClass().getSimpleName() + ": " + ex.getMessage());
            steps.add("the service method never ran; without @PreAuthorize this USER would have deleted a book");
            verdict = "REFUSED by the method rule — the URL rule alone would have let it through";
        }
        return new LabReport("Task 3.2 · method security", verdict, steps);
    }
}
