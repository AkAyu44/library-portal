package kz.iitu.library.token;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Lab 11, task F: the decision process of GET /invoices/{id}. In order: the bearer header, then every
 * token check (signature, algorithm, issuer, audience, expiry, purpose, scope), then the application
 * policy — RBAC for the action, ABAC for this particular invoice. The first failing stage ends the request.
 * 401 means «I do not know who you are»; 403 means «I know, and the answer is no».
 */
@Service
public class InvoiceAccess {

    public static final String SCOPE = "invoices:read";

    public record Result(int status, String decision, String reason, List<Check> checks, Invoice invoice) { }

    private final TokenValidator validator;
    private final Rbac rbac;
    private final Abac abac;
    private final Invoices invoices;
    private final AuditTrail audit;

    public InvoiceAccess(TokenValidator validator, Rbac rbac, Abac abac, Invoices invoices, AuditTrail audit) {
        this.validator = validator;
        this.rbac = rbac;
        this.abac = abac;
        this.invoices = invoices;
        this.audit = audit;
    }

    /** @param authorization the raw Authorization header (may be null); @param deviceManaged the device-posture signal */
    public Result read(String authorization, String invoiceId, boolean deviceManaged) {
        String resource = "invoice/" + invoiceId;
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            Result result = new Result(401, "DENY", "no bearer token",
                    List.of(Check.fail("Bearer token", "the Authorization header is missing or is not «Bearer <token>»")), null);
            audit.record("anonymous", "invoices:read", resource, "DENY", result.reason(), "-", "-");
            return result;
        }
        ValidationReport report = validator.validate(authorization.substring(7), SCOPE);
        List<Check> checks = new ArrayList<>();
        checks.add(Check.pass("Bearer token", "Authorization: Bearer <token> received"));
        checks.addAll(report.checks());
        if (!report.accepted()) {
            Check failure = report.firstFailure().orElseThrow();
            // an unverified token says nothing trustworthy about its subject, so the log does not repeat its claims
            int status = "Scope".equals(failure.name()) ? 403 : 401;
            Result result = new Result(status, "DENY", failure.name() + ": " + failure.detail(), checks, null);
            audit.record("unverified", "invoices:read", resource, "DENY", result.reason(), "-", "-");
            return result;
        }
        Jwt jwt = report.jwt();
        String subject = String.valueOf(jwt.payload().get("sub"));
        String tokenId = String.valueOf(jwt.payload().get("jti"));
        List<String> roles = jwt.payload().get("roles") instanceof List<?> list
                ? list.stream().map(String::valueOf).toList() : List.of();

        Rbac.Decision role = rbac.decide(roles, "invoices:read");
        checks.add(role.allowed() ? Check.pass("RBAC", role.reason()) : Check.fail("RBAC", role.reason()));
        if (!role.allowed()) {
            return finish(new Result(403, "DENY", "RBAC: " + role.reason(), checks, null), subject, resource, tokenId);
        }
        var found = invoices.find(invoiceId);
        if (found.isEmpty()) {
            checks.add(Check.fail("Resource", "no invoice " + invoiceId));
            return finish(new Result(404, "DENY", "no such invoice", checks, null), subject, resource, tokenId);
        }
        Invoice invoice = found.get();
        String department = String.valueOf(jwt.payload().get("department"));
        Abac.Outcome outcome = abac.evaluate(new Abac.Input(department, invoice.department(), invoice.classification(),
                deviceManaged, null));
        outcome.conditions().forEach(c -> checks.add(new Check("ABAC · " + c.name(), c.status(), c.detail())));
        if (!outcome.allowed()) {
            return finish(new Result(403, "DENY", "ABAC: " + outcome.reason(), checks, null), subject, resource, tokenId);
        }
        return finish(new Result(200, "ALLOW", "token valid, RBAC and ABAC satisfied", checks, invoice), subject, resource, tokenId);
    }

    private Result finish(Result result, String subject, String resource, String tokenId) {
        audit.record(subject, "invoices:read", resource, result.decision(), result.reason(),
                TokenSettings.POLICY_VERSION, tokenId);
        return result;
    }
}
