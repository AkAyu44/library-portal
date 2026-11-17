package kz.iitu.library;

import kz.iitu.library.token.Abac;
import kz.iitu.library.token.AuditTrail;
import kz.iitu.library.token.AuthorizationServer;
import kz.iitu.library.token.Check;
import kz.iitu.library.token.Directory;
import kz.iitu.library.token.Rbac;
import kz.iitu.library.token.TokenIssuer;
import kz.iitu.library.token.TokenIssuer.Defect;
import kz.iitu.library.token.TokenValidator;
import kz.iitu.library.token.ValidationReport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lab 11: tokens, OAuth 2.1 / PKCE, RBAC, ABAC and the invoice API. The tests use the real beans and the real
 * filter chain; the signing key is generated per run, so every token is minted by the code under test.
 */
@SpringBootTest
class Lab11TokenTests {

    @Autowired WebApplicationContext context;
    @Autowired TokenIssuer issuer;
    @Autowired TokenValidator validator;
    @Autowired Directory directory;
    @Autowired Rbac rbac;
    @Autowired Abac abac;
    @Autowired AuthorizationServer authorizationServer;
    @Autowired AuditTrail audit;

    MockMvc mvc;

    private final String verifier = "v".repeat(50);
    private final String challenge = AuthorizationServer.s256(verifier);

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        audit.clear();
    }

    private String token(String person, Defect defect) {
        return issuer.defective(directory.byId(person).orElseThrow(), defect);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    // ------------------------------------------------------------------ tasks A and B: the validator

    @Test
    @DisplayName("task B: a freshly minted access token passes every check")
    void validTokenIsAccepted() {
        ValidationReport report = validator.validate(token("alex", Defect.VALID), "invoices:read");
        assertThat(report.accepted()).isTrue();
        assertThat(report.checks()).noneMatch(Check::failed);
    }

    @ParameterizedTest(name = "{0} is refused by the check {1}")
    @CsvSource({
            "FOREIGN_KEY, Signature",
            "TAMPERED, Signature",
            "ALG_NONE, Algorithm",
            "ALG_HS256, Algorithm",
            "WRONG_ISSUER, Issuer (iss)",
            "WRONG_AUDIENCE, Audience (aud)",
            "EXPIRED, Expiry (exp / nbf)",
            "NO_SCOPE, Scope",
            "ID_TOKEN, Token purpose"})
    @DisplayName("task B: every defect is caught by the check that is meant to catch it")
    void defectIsCaught(Defect defect, String checkName) {
        ValidationReport report = validator.validate(token("alex", defect), "invoices:read");
        assertThat(report.accepted()).isFalse();
        assertThat(report.checks()).anyMatch(c -> c.name().equals(checkName) && c.failed());
    }

    @Test
    @DisplayName("task A: decoding works for a token whose signature is worthless")
    void decodingIsNotTrust() {
        ValidationReport report = validator.validate(token("alex", Defect.TAMPERED), null);
        assertThat(report.jwt()).isNotNull();
        assertThat(report.jwt().payload().get("roles")).isEqualTo(List.of("billing-admin"));   // readable...
        assertThat(report.accepted()).isFalse();                                               // ...and not believed
    }

    @Test
    @DisplayName("task A: text that is not a JWT is reported, not thrown")
    void garbageIsReported() {
        assertThat(validator.validate("not.a.jwt", null).accepted()).isFalse();
        assertThat(validator.validate("one-part", null).firstFailure().orElseThrow().name()).isEqualTo("Structure");
        assertThat(validator.validate("", null).accepted()).isFalse();
    }

    // ------------------------------------------------------------------ tasks D and E

    @ParameterizedTest(name = "{0} / {1} / {2} -> {3}")
    @CsvSource({"Alex, viewer, invoices:read, true", "Alex, viewer, invoices:update, false",
            "Sam, finance-analyst, reports:read, true", "Riley, billing-admin, users:manage, true"})
    @DisplayName("task D: the four RBAC decisions of the handout")
    void rbacDecisions(String user, String role, String permission, boolean allowed) {
        assertThat(rbac.decide(List.of(role), permission).allowed()).isEqualTo(allowed);
    }

    @ParameterizedTest(name = "case {0} -> {5}")
    @CsvSource({"1, finance, finance, internal, true, true", "2, sales, finance, internal, true, false",
            "3, finance, finance, confidential, true, false", "4, finance, finance, public, false, false"})
    @DisplayName("task E: the four ABAC decisions of the handout")
    void abacDecisions(int n, String subject, String resource, String classification, boolean managed, boolean allowed) {
        assertThat(abac.evaluate(new Abac.Input(subject, resource, classification, managed, null)).allowed())
                .isEqualTo(allowed);
    }

    @Test
    @DisplayName("task E: each denial is caused by exactly the condition the handout names")
    void abacDenialCauses() {
        assertThat(abac.evaluate(new Abac.Input("sales", "finance", "internal", true, null)).reason()).contains("department");
        assertThat(abac.evaluate(new Abac.Input("finance", "finance", "confidential", true, null)).reason()).contains("classification");
        assertThat(abac.evaluate(new Abac.Input("finance", "finance", "public", false, null)).reason()).contains("device_managed");
    }

    @Test
    @DisplayName("task E extension: the time window turns the policy into v2 and refuses night access")
    void abacTimeWindow() {
        Abac.Outcome day = abac.evaluate(new Abac.Input("finance", "finance", "internal", true, 14));
        Abac.Outcome night = abac.evaluate(new Abac.Input("finance", "finance", "internal", true, 3));
        assertThat(day.allowed()).isTrue();
        assertThat(night.allowed()).isFalse();
        assertThat(night.policyVersion()).isEqualTo("invoice-policy-v2");
    }

    // ------------------------------------------------------------------ task F: the resource server

    @Test
    @DisplayName("task F: valid token, internal invoice, managed device -> 200 and the invoice")
    void validRequestIsServed() throws Exception {
        mvc.perform(get("/api/lab11/invoices/INV-1001").header("Authorization", bearer(token("alex", Defect.VALID)))
                        .header("X-Device-Managed", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoice.id").value("INV-1001"))
                .andExpect(jsonPath("$.decision").value("ALLOW"));
    }

    @Test
    @DisplayName("task F: no token -> 401 with WWW-Authenticate; the URL rule leaves the token to the API")
    void noTokenIs401() throws Exception {
        mvc.perform(get("/api/lab11/invoices/INV-1001"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.containsString("Bearer")));
    }

    @ParameterizedTest(name = "{0} on {1} (managed={2}) -> {3}")
    @CsvSource({"EXPIRED, INV-1001, true, 401", "TAMPERED, INV-1001, true, 401", "ID_TOKEN, INV-1001, true, 401",
            "ALG_NONE, INV-1001, true, 401", "NO_SCOPE, INV-1001, true, 403", "VALID, INV-1003, true, 403",
            "VALID, INV-1004, false, 403", "VALID, INV-9999, true, 404", "VALID, INV-1004, true, 200"})
    @DisplayName("task F: the status of every negative case (401 unknown caller, 403 known and refused)")
    void negativeCases(Defect defect, String invoice, boolean managed, int expected) throws Exception {
        mvc.perform(get("/api/lab11/invoices/" + invoice).header("Authorization", bearer(token("alex", defect)))
                        .header("X-Device-Managed", String.valueOf(managed)))
                .andExpect(status().is(expected));
    }

    @Test
    @DisplayName("task F: a sales user is refused a finance invoice by ABAC although RBAC allows the action")
    void abacRefusesOtherDepartment() throws Exception {
        mvc.perform(get("/api/lab11/invoices/INV-1001").header("Authorization", bearer(token("sally", Defect.VALID)))
                        .header("X-Device-Managed", "true"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value(org.hamcrest.Matchers.startsWith("ABAC")));
    }

    @Test
    @DisplayName("task F.4: the audit log has subject, decision and jti, and never the token")
    void auditHasNoBearerToken() throws Exception {
        String valid = token("alex", Defect.VALID);
        mvc.perform(get("/api/lab11/invoices/INV-1001").header("Authorization", bearer(valid)).header("X-Device-Managed", "true"));
        mvc.perform(get("/api/lab11/invoices/INV-1001").header("Authorization", bearer(token("alex", Defect.TAMPERED))));
        List<AuditTrail.Entry> entries = audit.latest();
        assertThat(entries).hasSize(2);
        assertThat(entries.toString()).doesNotContain(valid).doesNotContain(valid.split("\\.")[2]);
        assertThat(entries.get(1).subject()).isEqualTo("alex");
        assertThat(entries.get(1).decision()).isEqualTo("ALLOW");
        assertThat(entries.get(0).subject()).isEqualTo("unverified");       // a forged token's claims are not trusted
    }

    // ------------------------------------------------------------------ task C: PKCE and the code

    @Test
    @DisplayName("task C: PKCE S256 matches the RFC 7636 example")
    void pkceChallengeMatchesRfcVector() {
        assertThat(AuthorizationServer.s256("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
                .isEqualTo("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM");
    }

    @Test
    @DisplayName("task C: the code is exchanged once, with the right verifier, and yields both tokens")
    void codeFlowWorksOnceOnly() {
        String code = authorizationServer.approve("alex", "workbench", "http://x/cb",
                List.of("openid", "invoices:read"), challenge, "n1");
        Map<String, Object> tokens = authorizationServer.exchange("authorization_code", code, "http://x/cb", "workbench", verifier);
        assertThat(tokens).containsKeys("access_token", "id_token").containsEntry("token_type", "Bearer");
        assertThat(validator.validate((String) tokens.get("access_token"), "invoices:read").accepted()).isTrue();
        assertThat(validator.validate((String) tokens.get("id_token"), null).accepted()).isFalse();   // wrong purpose
        assertThatThrownBy(() -> authorizationServer.exchange("authorization_code", code, "http://x/cb", "workbench", verifier))
                .hasMessageContaining("already used");
    }

    @Test
    @DisplayName("task C: a wrong code_verifier or redirect_uri is refused and burns the code")
    void wrongVerifierIsRefused() {
        String code = authorizationServer.approve("alex", "workbench", "http://x/cb", List.of("invoices:read"), challenge, null);
        assertThatThrownBy(() -> authorizationServer.exchange("authorization_code", code, "http://x/cb", "workbench", "w".repeat(50)))
                .hasMessageContaining("PKCE");
        assertThatThrownBy(() -> authorizationServer.exchange("authorization_code", code, "http://x/cb", "workbench", verifier))
                .hasMessageContaining("already used");
        String second = authorizationServer.approve("alex", "workbench", "http://x/cb", List.of("invoices:read"), challenge, null);
        assertThatThrownBy(() -> authorizationServer.exchange("authorization_code", second, "http://evil/cb", "workbench", verifier))
                .hasMessageContaining("redirect_uri");
    }

    @Test
    @DisplayName("task C: a request without PKCE, with a foreign redirect_uri or without state is refused")
    void authorizationRequestIsValidated() {
        String cb = "http://localhost/tokens/callback";
        assertThatThrownBy(() -> authorizationServer.validateRequest("code", "workbench", cb, "openid", "s", null, null, cb))
                .hasMessageContaining("PKCE");
        assertThatThrownBy(() -> authorizationServer.validateRequest("code", "workbench", "http://evil/cb", "openid", "s", challenge, "S256", cb))
                .hasMessageContaining("redirect_uri");
        assertThatThrownBy(() -> authorizationServer.validateRequest("code", "workbench", cb, "openid", "", challenge, "S256", cb))
                .hasMessageContaining("state");
        assertThatThrownBy(() -> authorizationServer.validateRequest("token", "workbench", cb, "openid", "s", challenge, "S256", cb))
                .hasMessageContaining("response_type");
    }

    @Test
    @DisplayName("task C: the token endpoint answers 400 invalid_grant with no CSRF token and no session")
    void tokenEndpointIsReachableWithoutCsrf() throws Exception {
        mvc.perform(post("/oauth2/token").param("grant_type", "authorization_code").param("code", "nope"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_grant"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }

    @Test
    @DisplayName("task C: the authorization page redirects an anonymous visitor to the login form")
    void authorizeNeedsLogin() throws Exception {
        mvc.perform(get("/oauth2/authorize?response_type=code")).andExpect(status().isFound());
    }

    @Test
    @DisplayName("the discovery document and the JWKS are public and publish no private key")
    void discoveryAndKeys() throws Exception {
        mvc.perform(get("/.well-known/openid-configuration")).andExpect(status().isOk())
                .andExpect(jsonPath("$.code_challenge_methods_supported[0]").value("S256"));
        mvc.perform(get("/oauth2/jwks")).andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kid").value("library-key-01"))
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }
}
