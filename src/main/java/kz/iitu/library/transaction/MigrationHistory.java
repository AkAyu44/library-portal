package kz.iitu.library.transaction;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/** Lab 9, task E: the rows of Flyway's flyway_schema_history table, as they are in PostgreSQL. */
@Component
public class MigrationHistory {

    /** One applied migration; checksum is the CRC32 of the script that Flyway validates on every start. */
    public record Migration(int rank, String version, String description, String script, Integer checksum,
                            LocalDateTime installedOn, int executionTimeMs, boolean success) { }

    private final JdbcTemplate jdbc;

    public MigrationHistory(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Migration> applied() {
        return jdbc.query("""
                select installed_rank, version, description, script, checksum, installed_on, execution_time, success
                from flyway_schema_history order by installed_rank""",
                (rs, n) -> new Migration(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        (Integer) rs.getObject(5), rs.getTimestamp(6).toLocalDateTime(), rs.getInt(7),
                        rs.getBoolean(8)));
    }
}
