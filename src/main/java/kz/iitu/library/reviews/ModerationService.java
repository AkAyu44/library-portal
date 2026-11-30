package kz.iitu.library.reviews;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Lab 13, variant 7, task 2: the review moderation check moved off the request thread. The slow part is simulated
 * by a sleep (a stand-in for a call to a moderation service). The method receives the review's id, not the
 * entity: it runs outside the caller's transaction and the caller's persistence context is gone by then.
 */
@Service
public class ModerationService {

    private static final Logger log = LoggerFactory.getLogger(ModerationService.class);
    private static final List<String> FORBIDDEN = List.of("http://", "https://", "spam", "buy now");

    private final ReviewRepository reviews;
    private final CacheManager caches;
    private final Duration delay;

    public ModerationService(ReviewRepository reviews, CacheManager caches,
                             @Value("${app.reviews.moderation-delay:2s}") Duration delay) {
        this.reviews = reviews;
        this.caches = caches;
        this.delay = delay;
    }

    /** Called through the Spring proxy by another bean, so it really runs on an async- thread. */
    @Async
    public CompletableFuture<ModerationResult> check(long reviewId) {
        return CompletableFuture.completedFuture(moderate(reviewId));
    }

    /**
     * The mistake of task 2: the same call made from another method of THIS class goes through "this", not through
     * the proxy, so @Async is not applied and the caller waits for the whole delay on its own thread.
     */
    public ModerationResult checkViaSelfInvocation(long reviewId) {
        return this.check(reviewId).join();
    }

    /** Variant 7: a long task for the executor experiment (how many threads run, how many tasks queue). */
    @Async
    public CompletableFuture<String> slowTask(Duration howLong) {
        sleep(howLong);
        return CompletableFuture.completedFuture(Thread.currentThread().getName());
    }

    private ModerationResult moderate(long reviewId) {
        long started = System.nanoTime();
        String thread = Thread.currentThread().getName();
        log.info("moderating review {} on {}", reviewId, thread);
        sleep(delay);                                            // stands in for the moderation service
        ReviewStatus decision = reviews.findById(reviewId).map(review -> {
            review.setStatus(isClean(review.getText()) ? ReviewStatus.APPROVED : ReviewStatus.REJECTED);
            reviews.save(review);
            evict(review.getBookId());                           // the moderation is a write path too
            return review.getStatus();
        }).orElse(null);                                         // deleted while it waited
        long took = Duration.ofNanos(System.nanoTime() - started).toMillis();
        log.info("review {} -> {} after {} ms on {}", reviewId, decision, took, thread);
        return new ModerationResult(reviewId, decision, thread, took);
    }

    static boolean isClean(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        return FORBIDDEN.stream().noneMatch(lower::contains);
    }

    private void evict(Long bookId) {
        Cache cache = caches.getCache(ReviewService.CACHE);
        if (cache != null) {
            cache.evict(bookId);
        }
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
