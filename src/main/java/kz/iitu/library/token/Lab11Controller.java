package kz.iitu.library.token;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lab 11: JSON for the token workbench (tasks A–F) and the protected invoice API of task F. */
@RestController
@RequestMapping("/api/lab11")
@Tag(name = "Lab 11 · Tokens")
public class Lab11Controller {

    /** The unsigned teaching sample of task A, claim for claim from the handout. */
    static final String SAMPLE_HEADER = "{\"alg\":\"RS256\",\"typ\":\"JWT\",\"kid\":\"training-key-01\"}";
    static final String SAMPLE_PAYLOAD = "{\"iss\":\"https://identity.example.edu\",\"sub\":\"user-1042\","
            + "\"aud\":\"https://api.example.edu\",\"iat\":1794301200,\"exp\":1794304800,"
            + "\"scope\":\"invoices:read profile\",\"roles\":[\"finance-analyst\"],\"department\":\"finance\"}";
    static final String SAMPLE_SIGNATURE = "c2FtcGxlLXVuc2lnbmVkLW5vdC1hLXZhbGlkLXNpZ25hdHVyZQ";

    private static final Map<String, String> CLAIM_MEANING = Map.ofEntries(
            Map.entry("iss", "issuer: who created and signed the token"),
            Map.entry("sub", "subject: whom the token is about"),
            Map.entry("aud", "audience: which API the token is meant for"),
            Map.entry("iat", "issued at (Unix seconds)"),
            Map.entry("nbf", "not before: invalid until this time"),
            Map.entry("exp", "expiry: invalid from this time on"),
            Map.entry("jti", "token identifier, safe to put in logs"),
            Map.entry("scope", "permissions the client was granted (space separated)"),
            Map.entry("roles", "ROLE: a named set of permissions (RBAC input)"),
            Map.entry("department", "ATTRIBUTE: a property of the user (ABAC input)"),
            Map.entry("client_id", "the client application the token was issued to"),
            Map.entry("nonce", "binds an ID Token to the client's login request"),
            Map.entry("name", "ID Token: display name of the user"),
            Map.entry("auth_time", "ID Token: when the user authenticated"));

    private final TokenValidator validator;
    private final TokenIssuer issuer;
    private final Directory directory;
    private final Rbac rbac;
    private final Abac abac;
    private final Invoices invoices;
    private final InvoiceAccess access;
    private final AuditTrail audit;
    private final TokenSettings settings;

    public Lab11Controller(TokenValidator validator, TokenIssuer issuer, Directory directory, Rbac rbac, Abac abac,
                           Invoices invoices, InvoiceAccess access, AuditTrail audit, TokenSettings settings) {
        this.validator = validator;
        this.issuer = issuer;
        this.directory = directory;
        this.rbac = rbac;
        this.abac = abac;
        this.invoices = invoices;
        this.access = access;
        this.audit = audit;
        this.settings = settings;
    }

    // ------------------------------------------------------------------------------------ task A

    @Operation(summary = "Lab 11, task A: the unsigned sample token of the handout")
    @GetMapping("/sample")
    public Map<String, Object> sample() {
        String token = Jwt.encode(SAMPLE_HEADER.getBytes(StandardCharsets.UTF_8)) + "."
                + Jwt.encode(SAMPLE_PAYLOAD.getBytes(StandardCharsets.UTF_8)) + "." + SAMPLE_SIGNATURE;
        return Map.of("token", token, "note", "synthetic and unsigned: it proves nothing");
    }

    public record TokenText(String token) { }

    @Operation(summary = "Lab 11, tasks A and B: take a token apart and validate it")
    @PostMapping("/inspect")
    public Map<String, Object> inspect(@RequestBody TokenText body) {
        ValidationReport report = validator.validate(body.token(), InvoiceAccess.SCOPE);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("decodable", report.jwt() != null);
        out.put("accepted", report.accepted());
        out.put("checks", report.checks());
        if (report.jwt() != null) {
            Jwt jwt = report.jwt();
            out.put("parts", jwt.parts());
            out.put("header", jwt.header());
            out.put("payload", jwt.payload());
            out.put("signatureBytes", jwt.signature().length);
            List<Map<String, Object>> claims = new ArrayList<>();
            jwt.payload().forEach((name, value) -> claims.add(Map.of("claim", name, "value", String.valueOf(value),
                    "meaning", CLAIM_MEANING.getOrDefault(name, "custom claim"))));
            out.put("claims", claims);
        }
        return out;
    }

    // ------------------------------------------------------------------------------------ task B

    @Operation(summary = "Lab 11, task B: mint a token for a person, optionally defective (training only)")
    @PostMapping("/mint")
    public Map<String, Object> mint(@RequestParam(defaultValue = "alex") String person,
                                    @RequestParam(defaultValue = "VALID") TokenIssuer.Defect defect) {
        Person who = directory.byId(person).orElseThrow(() -> new IllegalArgumentException("unknown person " + person));
        return Map.of("person", who, "defect", defect, "description", defect.description(),
                "token", issuer.defective(who, defect));
    }

    private record Scenario(String check, String scenario, TokenIssuer.Defect defect, String reportedCheck) { }

    @Operation(summary = "Lab 11, task B: the six scenarios of the validation checklist, run for real")
    @GetMapping("/checklist")
    public List<Map<String, Object>> checklist() {
        Person alex = directory.byId("alex").orElseThrow();
        List<Scenario> scenarios = List.of(
                new Scenario("Signature", "Signature cannot be verified with a trusted issuer key", TokenIssuer.Defect.FOREIGN_KEY, "Signature"),
                new Scenario("Issuer (iss)", "Issuer differs from the configured identity provider", TokenIssuer.Defect.WRONG_ISSUER, "Issuer (iss)"),
                new Scenario("Audience (aud)", "Token is intended for another API", TokenIssuer.Defect.WRONG_AUDIENCE, "Audience (aud)"),
                new Scenario("Expiry (exp)", "Current time is later than exp", TokenIssuer.Defect.EXPIRED, "Expiry (exp / nbf)"),
                new Scenario("Scope", "Token lacks invoices:read for a read request", TokenIssuer.Defect.NO_SCOPE, "Scope"),
                new Scenario("Token purpose", "An ID Token is presented to an API as an access token", TokenIssuer.Defect.ID_TOKEN, "Token purpose"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Scenario s : scenarios) {
            ValidationReport report = validator.validate(issuer.defective(alex, s.defect()), InvoiceAccess.SCOPE);
            Check hit = report.checks().stream().filter(c -> c.name().equals(s.reportedCheck())).findFirst().orElseThrow();
            boolean scope = s.check().equals("Scope");
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("check", s.check());
            row.put("scenario", s.scenario());
            row.put("expected", scope ? "Deny request" : "Reject");
            row.put("actual", report.accepted() ? "ACCEPTED" : (scope ? "DENIED" : "REJECTED"));
            row.put("detail", hit.detail());
            row.put("pass", !report.accepted() && hit.failed());
            rows.add(row);
        }
        return rows;
    }

    // ------------------------------------------------------------------------------------ task D

    private record RbacRequest(String user, String role, String action) { }

    @Operation(summary = "Lab 11, task D: the RBAC policy and the four requests of the handout")
    @GetMapping("/rbac")
    public Map<String, Object> rbacTable() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (RbacRequest r : List.of(new RbacRequest("Alex", "viewer", "invoices:read"),
                new RbacRequest("Alex", "viewer", "invoices:update"),
                new RbacRequest("Sam", "finance-analyst", "reports:read"),
                new RbacRequest("Riley", "billing-admin", "users:manage"))) {
            Rbac.Decision d = rbac.decide(List.of(r.role()), r.action());
            rows.add(Map.of("user", r.user(), "role", r.role(), "action", r.action(),
                    "decision", d.allowed() ? "ALLOW" : "DENY", "reason", d.reason()));
        }
        return Map.of("policy", Rbac.POLICY, "requests", rows);
    }

    @Operation(summary = "Lab 11, task D: ask the RBAC policy about any role and permission")
    @GetMapping("/rbac/check")
    public Map<String, Object> rbacCheck(@RequestParam String role, @RequestParam String permission) {
        Rbac.Decision d = rbac.decide(List.of(role), permission);
        return Map.of("decision", d.allowed() ? "ALLOW" : "DENY", "reason", d.reason());
    }

    // ------------------------------------------------------------------------------------ task E

    private record AbacCase(int n, String dept, String invoiceDept, String classification, boolean managed) { }

    @Operation(summary = "Lab 11, task E: the four ABAC cases of the handout")
    @GetMapping("/abac")
    public List<Map<String, Object>> abacTable() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (AbacCase c : List.of(new AbacCase(1, "finance", "finance", "internal", true),
                new AbacCase(2, "sales", "finance", "internal", true),
                new AbacCase(3, "finance", "finance", "confidential", true),
                new AbacCase(4, "finance", "finance", "public", false))) {
            Abac.Outcome o = abac.evaluate(new Abac.Input(c.dept(), c.invoiceDept(), c.classification(), c.managed(), null));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("case", c.n());
            row.put("department", c.dept());
            row.put("invoice", c.invoiceDept() + " / " + c.classification());
            row.put("managed", c.managed());
            row.put("decision", o.allowed() ? "ALLOW" : "DENY");
            row.put("reason", o.reason());
            row.put("conditions", o.conditions());
            rows.add(row);
        }
        return rows;
    }

    @Operation(summary = "Lab 11, task E: evaluate the ABAC policy for any attributes; hour adds the time-window extension")
    @GetMapping("/abac/check")
    public Map<String, Object> abacCheck(@RequestParam String subjectDepartment, @RequestParam String resourceDepartment,
                                         @RequestParam String classification, @RequestParam boolean deviceManaged,
                                         @RequestParam(required = false) Integer hour) {
        Abac.Outcome o = abac.evaluate(new Abac.Input(subjectDepartment, resourceDepartment, classification, deviceManaged, hour));
        return Map.of("decision", o.allowed() ? "ALLOW" : "DENY", "reason", o.reason(),
                "policyVersion", o.policyVersion(), "conditions", o.conditions());
    }

    // ------------------------------------------------------------------------------------ task F

    @Operation(summary = "Lab 11, task F: GET /invoices/{id} — the protected resource; send Authorization: Bearer <token>")
    @GetMapping("/invoices/{id}")
    public ResponseEntity<Map<String, Object>> invoice(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Managed", defaultValue = "false") boolean deviceManaged) {
        InvoiceAccess.Result result = access.read(authorization, id, deviceManaged);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("decision", result.decision());
        body.put("reason", result.reason());
        body.put("checks", result.checks());
        if (result.invoice() != null) {
            body.put("invoice", result.invoice());
        }
        ResponseEntity.BodyBuilder response = ResponseEntity.status(result.status());
        if (result.status() == 401) {
            response.header("WWW-Authenticate", "Bearer realm=\"invoices\", error=\"invalid_token\"");
        } else if (result.status() == 403 && result.reason().startsWith("Scope")) {
            response.header("WWW-Authenticate",
                    "Bearer realm=\"invoices\", error=\"insufficient_scope\", scope=\"invoices:read\"");
        }
        return response.body(body);
    }

    private record Negative(String name, String authorization, String invoice, boolean managed, int expected) { }

    @Operation(summary = "Lab 11, task F.3: the negative test cases, run against the real decision process")
    @GetMapping("/negative-tests")
    public List<Map<String, Object>> negativeTests() {
        Person alex = directory.byId("alex").orElseThrow();
        Person sally = directory.byId("sally").orElseThrow();
        List<Negative> cases = List.of(
                new Negative("no token at all", null, "INV-1001", true, 401),
                new Negative("expired token", bearer(alex, TokenIssuer.Defect.EXPIRED), "INV-1001", true, 401),
                new Negative("token with a changed payload", bearer(alex, TokenIssuer.Defect.TAMPERED), "INV-1001", true, 401),
                new Negative("ID Token used as access token", bearer(alex, TokenIssuer.Defect.ID_TOKEN), "INV-1001", true, 401),
                new Negative("alg = none", bearer(alex, TokenIssuer.Defect.ALG_NONE), "INV-1001", true, 401),
                new Negative("token without invoices:read", bearer(alex, TokenIssuer.Defect.NO_SCOPE), "INV-1001", true, 403),
                new Negative("sales user, finance invoice (ABAC)", bearer(sally, TokenIssuer.Defect.VALID), "INV-1001", true, 403),
                new Negative("confidential invoice (ABAC)", bearer(alex, TokenIssuer.Defect.VALID), "INV-1003", true, 403),
                new Negative("unmanaged device (ABAC)", bearer(alex, TokenIssuer.Defect.VALID), "INV-1004", false, 403),
                new Negative("positive control: valid token, internal invoice", bearer(alex, TokenIssuer.Defect.VALID), "INV-1001", true, 200));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Negative n : cases) {
            InvoiceAccess.Result r = access.read(n.authorization(), n.invoice(), n.managed());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("case", n.name());
            row.put("invoice", n.invoice());
            row.put("expected", n.expected());
            row.put("actual", r.status());
            row.put("reason", r.reason());
            row.put("pass", r.status() == n.expected());
            rows.add(row);
        }
        return rows;
    }

    private String bearer(Person person, TokenIssuer.Defect defect) {
        return "Bearer " + issuer.defective(person, defect);
    }

    @Operation(summary = "Lab 11, task F.4: the audit log (no bearer tokens in it)")
    @GetMapping("/audit")
    public List<AuditTrail.Entry> auditLog() {
        return audit.latest();
    }

    @Operation(summary = "Lab 11: people, invoices and settings the workbench shows")
    @GetMapping("/directory")
    public Map<String, Object> people() {
        return Map.of("people", directory.all(), "invoices", invoices.all(),
                "issuer", settings.issuer(), "audience", settings.audience());
    }
}
