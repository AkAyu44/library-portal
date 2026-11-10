package kz.iitu.library.security;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Lab 10, variant 7: a read-only view of persistent_logins for the workbench and the admin page.
 * The token column is never shown — it is the secret half of the cookie; the series is shortened.
 */
@Component
public class RememberMeTokens {

    private static final int SHOWN_CHARS = 8;

    /** One remembered browser. */
    public record Row(String username, String series, LocalDateTime lastUsed, LocalDateTime expiresAt) {
        public boolean expired() {
            return expiresAt.isBefore(LocalDateTime.now());
        }
    }

    private final JdbcTemplate jdbc;
    private final PersistentTokenRepository repository;

    public RememberMeTokens(JdbcTemplate jdbc, PersistentTokenRepository repository) {
        this.jdbc = jdbc;
        this.repository = repository;
    }

    public List<Row> all() {
        return jdbc.query("select username, series, last_used from persistent_logins order by last_used desc",
                (rs, n) -> row(rs.getString(1), rs.getString(2), rs.getTimestamp(3).toLocalDateTime()));
    }

    public List<Row> of(String username) {
        return all().stream().filter(r -> r.username().equals(username)).toList();
    }

    /** Signs every remembered browser of this user out (the same call logout makes). */
    public void revoke(String username) {
        repository.removeUserTokens(username);
    }

    private static Row row(String username, String series, LocalDateTime lastUsed) {
        String shown = series.length() > SHOWN_CHARS ? series.substring(0, SHOWN_CHARS) + "…" : series;
        return new Row(username, shown, lastUsed, lastUsed.plus(SecurityConfiguration.REMEMBER_ME_VALIDITY));
    }
}
