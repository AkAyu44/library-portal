package kz.iitu.library.token;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lab 11, task C: a small authorization server — the part that issues tokens. It implements the
 * Authorization Code flow with PKCE as OAuth 2.1 requires it: a one-time code bound to the client,
 * the redirect URI and the code_challenge, exchanged only against the matching code_verifier.
 */
@Component
public class AuthorizationServer {

    /** What the server remembers between «redirect with a code» and «exchange the code». */
    record Grant(String personId, String clientId, String redirectUri, List<String> scopes,
                 String codeChallenge, String nonce, Instant expiresAt) { }

    /** An OAuth error: {@code error} is the registered code, the message is for the developer. */
    public static class OAuthException extends RuntimeException {
        private final String error;

        public OAuthException(String error, String description) {
            super(description);
            this.error = error;
        }

        public String error() {
            return error;
        }
    }

    private final TokenIssuer issuer;
    private final Directory directory;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Grant> codes = new ConcurrentHashMap<>();

    public AuthorizationServer(TokenIssuer issuer, Directory directory, Clock clock) {
        this.issuer = issuer;
        this.directory = directory;
        this.clock = clock;
    }

    /**
     * Checks an authorization request. Problems with client_id or redirect_uri are thrown, and the caller
     * must NOT redirect there — sending the user (and an error) to an unverified address is an open redirect.
     */
    public List<String> validateRequest(String responseType, String clientId, String redirectUri, String scope,
                                        String state, String challenge, String method, String expectedRedirect) {
        if (!TokenSettings.CLIENT_ID.equals(clientId)) {
            throw new OAuthException("unauthorized_client", "unknown client_id");
        }
        if (!expectedRedirect.equals(redirectUri)) {
            throw new OAuthException("invalid_request", "redirect_uri is not registered for this client (exact match required)");
        }
        if (!"code".equals(responseType)) {
            throw new OAuthException("unsupported_response_type", "only response_type=code exists in OAuth 2.1");
        }
        if (challenge == null || challenge.length() < 43 || !"S256".equals(method)) {
            throw new OAuthException("invalid_request", "PKCE is mandatory: code_challenge with code_challenge_method=S256");
        }
        if (state == null || state.isBlank()) {
            throw new OAuthException("invalid_request", "state is required: it ties the response to this browser's request");
        }
        List<String> scopes = scope == null || scope.isBlank() ? List.of() : List.of(scope.trim().split("\\s+"));
        for (String s : scopes) {
            if (!TokenSettings.KNOWN_SCOPES.contains(s)) {
                throw new OAuthException("invalid_scope", "unknown scope " + s);
            }
        }
        return scopes;
    }

    /** The user said yes on the consent page: a one-time code that lives 60 seconds. */
    public String approve(String personId, String clientId, String redirectUri, List<String> scopes,
                          String challenge, String nonce) {
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String code = Jwt.encode(bytes);
        codes.put(code, new Grant(personId, clientId, redirectUri, scopes, challenge, nonce,
                clock.instant().plus(TokenSettings.CODE_TTL)));
        return code;
    }

    /** The token endpoint: code + code_verifier in, tokens out. A code works once, whatever happens. */
    public Map<String, Object> exchange(String grantType, String code, String redirectUri, String clientId, String verifier) {
        if (!"authorization_code".equals(grantType)) {
            throw new OAuthException("unsupported_grant_type", "this server issues tokens for authorization_code only");
        }
        Grant grant = code == null ? null : codes.remove(code);
        if (grant == null) {
            throw new OAuthException("invalid_grant", "the code is unknown or was already used");
        }
        if (grant.expiresAt().isBefore(clock.instant())) {
            throw new OAuthException("invalid_grant", "the code has expired");
        }
        if (!grant.clientId().equals(clientId) || !grant.redirectUri().equals(redirectUri)) {
            throw new OAuthException("invalid_grant", "client_id or redirect_uri differ from the authorization request");
        }
        if (verifier == null || !s256(verifier).equals(grant.codeChallenge())) {
            throw new OAuthException("invalid_grant", "code_verifier does not match the code_challenge (PKCE)");
        }
        Person person = directory.byId(grant.personId()).orElseThrow();
        List<String> apiScopes = grant.scopes().stream().filter(s -> !s.equals("openid")).toList();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("access_token", issuer.access(person, apiScopes));
        response.put("token_type", "Bearer");
        response.put("expires_in", TokenSettings.ACCESS_TTL.toSeconds());
        response.put("scope", String.join(" ", grant.scopes()));
        if (grant.scopes().contains("openid")) {
            response.put("id_token", issuer.id(person, clientId, grant.nonce()));
        }
        return response;
    }

    /** code_challenge = BASE64URL(SHA-256(code_verifier)) — RFC 7636. */
    public static String s256(String verifier) {
        try {
            return Jwt.encode(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
