package kz.iitu.library.token;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

/** Lab 11: the fixed facts a resource server is configured with — who it trusts, and who it is. */
@Component
public class TokenSettings {

    public static final String CLIENT_ID = "workbench";
    public static final String CALLBACK_PATH = "/tokens/callback";
    public static final List<String> KNOWN_SCOPES = List.of("openid", "profile", "invoices:read", "invoices:update");
    public static final Duration ACCESS_TTL = Duration.ofMinutes(15);
    public static final Duration CODE_TTL = Duration.ofSeconds(60);
    public static final String POLICY_VERSION = "invoice-policy-v1";

    private final String issuer;
    private final String audience;

    public TokenSettings(@Value("${app.token.issuer:http://localhost:8080}") String issuer,
                         @Value("${app.token.audience:library-invoices-api}") String audience) {
        this.issuer = issuer;
        this.audience = audience;
    }

    public String issuer() {
        return issuer;
    }

    public String audience() {
        return audience;
    }

    @Configuration
    static class ClockConfiguration {
        @Bean
        Clock tokenClock() {
            return Clock.systemUTC();
        }
    }
}
