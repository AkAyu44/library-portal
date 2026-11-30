package kz.iitu.library.reviews;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Lab 13, variant 7, task 3: the weekly digest, cron "Monday 09:00" in an explicit zone (Asia/Almaty): a cron
 * without a zone silently follows the server's time zone, so the same jar would fire at a different moment in
 * Frankfurt. The cron and the zone are properties only so that the defence can show the job running every ten
 * seconds; the defaults are the variant's.
 */
@Component
public class DigestJob {

    public static final String DEFAULT_CRON = "0 0 9 * * MON";
    public static final String DEFAULT_ZONE = "Asia/Almaty";

    private static final Logger log = LoggerFactory.getLogger(DigestJob.class);

    private final ReviewRepository reviews;
    private final Clock clock;
    private final String cron;
    private final ZoneId zone;
    private final AtomicReference<Run> last = new AtomicReference<>();

    public DigestJob(ReviewRepository reviews, Clock clock,
                     @Value("${app.reviews.digest-cron:" + DEFAULT_CRON + "}") String cron,
                     @Value("${app.reviews.zone:" + DEFAULT_ZONE + "}") String zone) {
        this.reviews = reviews;
        this.clock = clock;
        this.cron = cron;
        this.zone = ZoneId.of(zone);
    }

    @Scheduled(cron = "${app.reviews.digest-cron:" + DEFAULT_CRON + "}", zone = "${app.reviews.zone:" + DEFAULT_ZONE + "}")
    void weeklyDigest() {
        Run run = digest();
        log.info("weekly digest: {} new reviews in the last 7 days, {} pending (thread {})",
                run.newReviews(), run.pending(), run.thread());
    }

    /** The body of the job, callable from a test or from the page without waiting for Monday. */
    public Run digest() {
        long fresh = reviews.countByCreatedAtAfter(LocalDateTime.now(clock).minusDays(7));
        Run run = new Run(Instant.now(clock), Thread.currentThread().getName(), fresh,
                reviews.countByStatus(ReviewStatus.PENDING));
        last.set(run);
        return run;
    }

    public Run lastRun() {
        return last.get();
    }

    public String cron() {
        return cron;
    }

    public ZoneId zone() {
        return zone;
    }

    /** The next moment the trigger fires, in the job's own zone. */
    public ZonedDateTime nextFire() {
        return CronExpression.parse(cron).next(ZonedDateTime.now(clock).withZoneSameInstant(zone));
    }

    public record Run(Instant at, String thread, long newReviews, long pending) { }
}
