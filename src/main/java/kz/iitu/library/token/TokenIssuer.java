package kz.iitu.library.token;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Lab 11: the token endpoint's pen. {@link #access} and {@link #id} build the two kinds of token the
 * OpenID Connect flow returns; {@link #defective} builds the broken variants of tasks B and F on purpose —
 * each one differs from a valid access token in exactly one respect.
 */
@Component
public class TokenIssuer {

    /** One way of getting a token wrong. */
    public enum Defect {
        VALID("valid token"),
        EXPIRED("expired token (exp in the past)"),
        WRONG_ISSUER("issued by another identity provider"),
        WRONG_AUDIENCE("intended for another API"),
        NO_SCOPE("lacks the invoices:read scope"),
        ID_TOKEN("an ID Token presented as an access token"),
        FOREIGN_KEY("signed with a key the API does not trust"),
        TAMPERED("payload edited after signing (roles changed)"),
        ALG_NONE("alg = none, no signature"),
        ALG_HS256("alg = HS256 (key-confusion attempt)");

        private final String description;

        Defect(String description) {
            this.description = description;
        }

        public String description() {
            return description;
        }
    }

    private final TokenKeys keys;
    private final TokenSettings settings;
    private final Clock clock;

    public TokenIssuer(TokenKeys keys, TokenSettings settings, Clock clock) {
        this.keys = keys;
        this.settings = settings;
        this.clock = clock;
    }

    public String access(Person person, List<String> scopes) {
        return build(accessHeader(), accessClaims(person, scopes), keys::sign);
    }

    /** The OIDC ID Token: for the client («aud» is the client id), carries who signed in, never sent to the API. */
    public String id(Person person, String clientId, String nonce) {
        Instant now = clock.instant();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", settings.issuer());
        claims.put("sub", person.id());
        claims.put("aud", clientId);
        claims.put("iat", now.getEpochSecond());
        claims.put("exp", now.plus(TokenSettings.ACCESS_TTL).getEpochSecond());
        if (nonce != null && !nonce.isBlank()) {
            claims.put("nonce", nonce);
        }
        claims.put("name", person.name());
        claims.put("auth_time", now.getEpochSecond());
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", TokenKeys.ALGORITHM);
        header.put("typ", "JWT");
        header.put("kid", TokenKeys.KEY_ID);
        return build(header, claims, keys::sign);
    }

    public String defective(Person person, Defect defect) {
        List<String> scopes = List.of("invoices:read", "profile");
        Map<String, Object> header = accessHeader();
        Map<String, Object> claims = accessClaims(person, scopes);
        Instant now = clock.instant();
        switch (defect) {
            case VALID -> { }
            case EXPIRED -> {
                claims.put("iat", now.minusSeconds(7200).getEpochSecond());
                claims.put("nbf", now.minusSeconds(7200).getEpochSecond());
                claims.put("exp", now.minusSeconds(3600).getEpochSecond());
            }
            case WRONG_ISSUER -> claims.put("iss", "https://evil-idp.example.net");
            case WRONG_AUDIENCE -> claims.put("aud", "https://payroll.example.edu");
            case NO_SCOPE -> claims.put("scope", "profile");
            case ID_TOKEN -> {
                return id(person, TokenSettings.CLIENT_ID, null);
            }
            case FOREIGN_KEY -> {
                return build(header, claims, keys::signWithForeignKey);
            }
            case TAMPERED -> {
                String good = build(header, claims, keys::sign);
                String[] parts = good.split("\\.");
                Map<String, Object> forged = new LinkedHashMap<>(claims);
                forged.put("roles", List.of("billing-admin"));
                return Jwt.encodeJson(header) + "." + Jwt.encodeJson(forged) + "." + parts[2];
            }
            case ALG_NONE -> {
                header.put("alg", "none");
                return Jwt.encodeJson(header) + "." + Jwt.encodeJson(claims) + ".";
            }
            case ALG_HS256 -> {
                header.put("alg", "HS256");
                // the attacker "signs" with the publicly known key bytes as an HMAC secret
                return build(header, claims, input -> hmac(input, keys.publicKey().getEncoded()));
            }
            default -> throw new IllegalArgumentException(defect.name());
        }
        return build(header, claims, keys::sign);
    }

    private Map<String, Object> accessHeader() {
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", TokenKeys.ALGORITHM);
        header.put("typ", "at+jwt");              // RFC 9068: the token's purpose is written in its header
        header.put("kid", TokenKeys.KEY_ID);
        return header;
    }

    private Map<String, Object> accessClaims(Person person, List<String> scopes) {
        Instant now = clock.instant();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", settings.issuer());
        claims.put("sub", person.id());
        claims.put("aud", settings.audience());
        claims.put("iat", now.getEpochSecond());
        claims.put("nbf", now.getEpochSecond());
        claims.put("exp", now.plus(TokenSettings.ACCESS_TTL).getEpochSecond());
        claims.put("jti", UUID.randomUUID().toString());
        claims.put("client_id", TokenSettings.CLIENT_ID);
        claims.put("scope", String.join(" ", scopes));
        claims.put("roles", person.roles());
        claims.put("department", person.department());
        return claims;
    }

    private static String build(Map<String, Object> header, Map<String, Object> claims,
                                java.util.function.Function<String, byte[]> signer) {
        String input = Jwt.encodeJson(header) + "." + Jwt.encodeJson(claims);
        return input + "." + Jwt.encode(signer.apply(input));
    }

    private static byte[] hmac(String input, byte[] secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(input.getBytes(StandardCharsets.US_ASCII));
        } catch (java.security.GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
