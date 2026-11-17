package kz.iitu.library.token;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lab 11, task D: role-based access control. A role is only a named set of permissions; the decision
 * looks at nothing but «does one of the user's roles hold this permission».
 */
@Component
public class Rbac {

    /** The policy of the handout. */
    public static final Map<String, List<String>> POLICY = new LinkedHashMap<>();

    static {
        POLICY.put("viewer", List.of("invoices:read"));
        POLICY.put("finance-analyst", List.of("invoices:read", "reports:read"));
        POLICY.put("billing-admin", List.of("invoices:read", "invoices:update", "users:manage"));
    }

    public record Decision(boolean allowed, String reason) { }

    public Decision decide(List<String> roles, String permission) {
        for (String role : roles) {
            List<String> held = POLICY.getOrDefault(role, List.of());
            if (held.contains(permission)) {
                return new Decision(true, role + " holds " + permission + " (" + role + ": " + String.join(", ", held) + ")");
            }
        }
        String described = roles.stream().map(r -> r + ": " + String.join(", ", POLICY.getOrDefault(r, List.of())))
                .reduce((a, b) -> a + "; " + b).orElse("no roles");
        return new Decision(false, "no role holds " + permission + " (" + described + ")");
    }
}
