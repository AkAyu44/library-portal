package kz.iitu.library.token;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Lab 11, task F.4: the audit log of the resource server. A record says who did what to which resource,
 * what was decided and under which policy — and never the bearer token itself, which is a password for
 * as long as it lives. The token's own identifier (jti) is stored instead, so a record can still be tied
 * to one token. Kept in memory, the newest 100 entries.
 */
@Component
public class AuditTrail {

    public record Entry(Instant at, String subject, String action, String resource, String decision,
                        String reason, String policyVersion, String tokenId) { }

    private static final int CAPACITY = 100;

    private final Clock clock;
    private final List<Entry> entries = new ArrayList<>();

    public AuditTrail(Clock clock) {
        this.clock = clock;
    }

    public synchronized void record(String subject, String action, String resource, String decision,
                                    String reason, String policyVersion, String tokenId) {
        entries.add(0, new Entry(clock.instant(), subject, action, resource, decision, reason, policyVersion, tokenId));
        if (entries.size() > CAPACITY) {
            entries.remove(entries.size() - 1);
        }
    }

    public synchronized List<Entry> latest() {
        return List.copyOf(entries);
    }

    public synchronized void clear() {
        entries.clear();
    }
}
