package kz.iitu.library.reviews;

import com.github.benmanes.caffeine.cache.stats.CacheStats;
import kz.iitu.library.persistence.SqlRecorder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * Lab 13: the measurements of the cache, the executor and the scheduler as JSON, so every number of the report
 * comes from the running application. Nothing here is a business endpoint.
 */
@RestController
@RequestMapping("/api/lab13")
public class Lab13Controller {

    private final ReviewService reviews;
    private final ModerationService moderation;
    private final CacheManager caches;
    private final Executor executor;
    private final DigestJob digest;

    public Lab13Controller(ReviewService reviews, ModerationService moderation, CacheManager caches,
                           @Qualifier("applicationTaskExecutor") Executor executor, DigestJob digest) {
        this.reviews = reviews;
        this.moderation = moderation;
        this.caches = caches;
        this.executor = executor;
        this.digest = digest;
    }

    /** Task 1: the same read, with the number of SQL statements it needed (1 on a miss, 0 on a hit). */
    @GetMapping("/read/{bookId}")
    public Map<String, Object> read(@PathVariable long bookId) {
        SqlRecorder.start();
        long started = System.nanoTime();
        BookReviews result;
        List<String> sql;
        try {
            result = reviews.forBook(bookId);
        } finally {
            sql = SqlRecorder.stop();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("bookId", bookId);
        body.put("sqlStatements", sql.size());
        body.put("source", sql.isEmpty() ? "cache (no SQL)" : "database");
        body.put("elapsedMicros", (System.nanoTime() - started) / 1_000);
        body.put("reviews", result.count());
        body.put("averageRating", result.averageRating());
        return body;
    }

    /** Task 1: the cache seen from outside (what /actuator/caches shows, plus the Caffeine statistics). */
    @GetMapping("/cache")
    public Map<String, Object> cache() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("cacheManager", caches.getClass().getSimpleName());
        body.put("cacheNames", caches.getCacheNames());
        if (caches.getCache(ReviewService.CACHE) instanceof CaffeineCache caffeine) {
            CacheStats stats = caffeine.getNativeCache().stats();
            body.put("keys", caffeine.getNativeCache().asMap().keySet());
            body.put("estimatedSize", caffeine.getNativeCache().estimatedSize());
            body.put("hits", stats.hitCount());
            body.put("misses", stats.missCount());
            body.put("evictions", stats.evictionCount());
            body.put("hitRate", stats.hitRate());
            body.put("valueType", caffeine.getNativeCache().asMap().values().stream().findFirst()
                    .map(value -> value.getClass().getSimpleName()).orElse("(empty)"));
        }
        return body;
    }

    /** Task 2: the pool as configured and as it is right now. */
    @GetMapping("/executor")
    public Map<String, Object> executor() {
        return snapshot();
    }

    /**
     * Defence question 3: submit N slow tasks at once and see how many threads run, how many wait in the queue and
     * how many are rejected. With core 4, max 8, queue 50 and 55 tasks: 5 threads, 50 queued, none rejected.
     */
    @PostMapping("/flood")
    public Map<String, Object> flood(@RequestParam(defaultValue = "55") int tasks,
                                     @RequestParam(defaultValue = "3") int seconds) {
        int rejected = 0;
        for (int i = 0; i < tasks; i++) {
            try {
                moderation.slowTask(Duration.ofSeconds(seconds));
            } catch (TaskRejectedException e) {
                rejected++;
            }
        }
        Map<String, Object> body = snapshot();
        body.put("submitted", tasks);
        body.put("rejected", rejected);
        return body;
    }

    /** Task 3: the weekly digest job — its trigger, its zone, the next fire time and the last run. */
    @GetMapping("/scheduler")
    public Map<String, Object> scheduler() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("cron", digest.cron());
        body.put("zone", digest.zone().getId());
        body.put("nextFire", digest.nextFire().toString());
        body.put("lastRun", digest.lastRun());
        return body;
    }

    private Map<String, Object> snapshot() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("executorClass", executor.getClass().getSimpleName());
        if (executor instanceof ThreadPoolTaskExecutor pool) {
            body.put("threadNamePrefix", pool.getThreadNamePrefix());
            body.put("corePoolSize", pool.getCorePoolSize());
            body.put("maxPoolSize", pool.getMaxPoolSize());
            body.put("queueCapacity", pool.getQueueCapacity());
            body.put("poolSizeNow", pool.getPoolSize());
            body.put("activeNow", pool.getActiveCount());
            body.put("queuedNow", pool.getThreadPoolExecutor().getQueue().size());
        }
        return body;
    }
}
