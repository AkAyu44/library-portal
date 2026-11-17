package kz.iitu.library.token;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Lab 11, task B: everything a resource server must check before it believes a token. The checks run in
 * this order and all of them are reported (the resource API stops at the first failure, the workbench
 * shows every line): structure, algorithm allow-list, signature with the trusted key, issuer, audience,
 * expiry and not-before, token purpose, and finally the scope the request needs.
 */
@Component
public class TokenValidator {

    static final String ALLOWED_ALGORITHM = TokenKeys.ALGORITHM;

    private final TokenKeys keys;
    private final TokenSettings settings;
    private final Clock clock;

    public TokenValidator(TokenKeys keys, TokenSettings settings, Clock clock) {
        this.keys = keys;
        this.settings = settings;
        this.clock = clock;
    }

    /** @param requiredScope the scope the request needs, or {@code null} when only the token itself is judged */
    public ValidationReport validate(String token, String requiredScope) {
        Jwt jwt;
        try {
            jwt = Jwt.parse(token);
        } catch (Jwt.MalformedTokenException ex) {
            List<Check> checks = new ArrayList<>();
            checks.add(Check.fail("Structure", ex.getMessage()));
            for (String name : List.of("Algorithm", "Signature", "Issuer (iss)", "Audience (aud)",
                    "Expiry (exp / nbf)", "Token purpose", "Scope")) {
                checks.add(Check.skipped(name, "not reached: the token could not be read"));
            }
            return new ValidationReport(false, checks, null);
        }
        List<Check> checks = new ArrayList<>();
        checks.add(Check.pass("Structure", "3 parts, header and payload are JSON"));
        checks.add(algorithm(jwt));
        checks.add(signature(jwt));
        checks.add(issuer(jwt));
        checks.add(audience(jwt));
        checks.add(expiry(jwt));
        checks.add(purpose(jwt));
        checks.add(requiredScope == null ? Check.skipped("Scope", "no scope required by this request")
                : scope(jwt, requiredScope));
        return new ValidationReport(checks.stream().noneMatch(Check::failed), checks, jwt);
    }

    private Check algorithm(Jwt jwt) {
        Object alg = jwt.header().get("alg");
        // the server decides which algorithm it accepts; the token's own header is never trusted to choose
        return ALLOWED_ALGORITHM.equals(alg)
                ? Check.pass("Algorithm", "alg = RS256, the only algorithm this API accepts")
                : Check.fail("Algorithm", "alg = " + alg + " is not allowed (none and HMAC are refused; only RS256)");
    }

    private Check signature(Jwt jwt) {
        if (!ALLOWED_ALGORITHM.equals(jwt.header().get("alg"))) {
            return Check.fail("Signature", "cannot be verified: the algorithm is not allowed");
        }
        if (!TokenKeys.KEY_ID.equals(jwt.header().get("kid"))) {
            return Check.fail("Signature", "kid = " + jwt.header().get("kid") + " is not a key of the trusted issuer");
        }
        return keys.verify(jwt.signingInput(), jwt.signature())
                ? Check.pass("Signature", "valid for the issuer's public key " + TokenKeys.KEY_ID)
                : Check.fail("Signature", "does not match the trusted issuer key: the token is forged or was changed");
    }

    private Check issuer(Jwt jwt) {
        Object iss = jwt.payload().get("iss");
        return settings.issuer().equals(iss)
                ? Check.pass("Issuer (iss)", "iss = " + iss)
                : Check.fail("Issuer (iss)", "iss = " + iss + ", expected " + settings.issuer());
    }

    private Check audience(Jwt jwt) {
        Object aud = jwt.payload().get("aud");
        boolean ok = aud instanceof Collection<?> many ? many.contains(settings.audience()) : settings.audience().equals(aud);
        return ok ? Check.pass("Audience (aud)", "aud contains " + settings.audience())
                : Check.fail("Audience (aud)", "aud = " + aud + ", this API is " + settings.audience());
    }

    private Check expiry(Jwt jwt) {
        long now = clock.instant().getEpochSecond();
        if (!(jwt.payload().get("exp") instanceof Number exp)) {
            return Check.fail("Expiry (exp / nbf)", "no exp claim: a token that never expires is refused");
        }
        if (exp.longValue() <= now) {
            return Check.fail("Expiry (exp / nbf)", "expired " + (now - exp.longValue()) + " s ago");
        }
        if (jwt.payload().get("nbf") instanceof Number nbf && nbf.longValue() > now) {
            return Check.fail("Expiry (exp / nbf)", "not valid yet: nbf is " + (nbf.longValue() - now) + " s ahead");
        }
        return Check.pass("Expiry (exp / nbf)", "valid for another " + (exp.longValue() - now) + " s");
    }

    private Check purpose(Jwt jwt) {
        Object typ = jwt.header().get("typ");
        return "at+jwt".equals(typ)
                ? Check.pass("Token purpose", "typ = at+jwt: an access token")
                : Check.fail("Token purpose", "typ = " + typ + ": not an access token (an ID Token is for the client, not for an API)");
    }

    private Check scope(Jwt jwt, String required) {
        List<String> granted = scopesOf(jwt);
        return granted.contains(required)
                ? Check.pass("Scope", "scope contains " + required)
                : Check.fail("Scope", "scope = \"" + String.join(" ", granted) + "\" lacks " + required);
    }

    static List<String> scopesOf(Jwt jwt) {
        return jwt.payload().get("scope") instanceof String s && !s.isBlank()
                ? Arrays.asList(s.trim().split("\\s+")) : List.of();
    }
}
