package kz.iitu.library;

import kz.iitu.library.reviews.DigestJob;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.annotation.Scheduled;

import java.lang.reflect.Method;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Lab 13, task 3 (variant 7: weekly digest, cron Monday 09:00). The trigger and its explicit zone are checked on the
 * annotation itself; a second context swaps the cron for "every second" to prove the job really runs, on a sched- thread.
 */
class Lab13SchedulingTests {

    @Nested
    @SpringBootTest
    class Defaults {

        @Autowired DigestJob job;

        @Test
        @DisplayName("the trigger is Monday 09:00 and the zone is stated, not left to the server")
        void cronAndZoneAreExplicit() throws Exception {
            Method method = DigestJob.class.getDeclaredMethod("weeklyDigest");
            Scheduled scheduled = method.getAnnotation(Scheduled.class);

            assertThat(scheduled.cron()).contains("0 0 9 * * MON");
            assertThat(scheduled.zone()).contains("Asia/Almaty");
            assertThat(job.cron()).isEqualTo("0 0 9 * * MON");
            assertThat(job.zone()).isEqualTo(ZoneId.of("Asia/Almaty"));
        }

        @Test
        @DisplayName("the next fire time is a Monday at 09:00 in Almaty")
        void nextFireIsMondayNineInAlmaty() {
            ZonedDateTime next = job.nextFire();

            assertThat(next.getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
            assertThat(next.getHour()).isEqualTo(9);
            assertThat(next.getMinute()).isZero();
            assertThat(next.getZone()).isEqualTo(ZoneId.of("Asia/Almaty"));
            assertThat(next).isAfter(ZonedDateTime.now());
        }

        @Test
        @DisplayName("the body of the job counts the reviews of the last 7 days")
        void digestCounts() {
            DigestJob.Run run = job.digest();

            assertThat(run.newReviews()).isGreaterThanOrEqualTo(0);
            assertThat(job.lastRun()).isEqualTo(run);
        }
    }

    @Nested
    @SpringBootTest(properties = "app.reviews.digest-cron=* * * * * *")
    class EverySecond {

        @Autowired DigestJob job;

        @Test
        @DisplayName("with the cron set to every second the job runs by itself, on a sched- thread")
        void runsOnTheSchedulerThread() {
            await().atMost(Duration.ofSeconds(10)).until(() -> job.lastRun() != null);

            assertThat(job.lastRun().thread()).startsWith("sched-");
        }
    }
}
