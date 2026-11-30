package kz.iitu.library;

import kz.iitu.library.repository.BookRepository;
import kz.iitu.library.reviews.ModerationResult;
import kz.iitu.library.reviews.ModerationService;
import kz.iitu.library.reviews.ReviewDto;
import kz.iitu.library.reviews.ReviewRepository;
import kz.iitu.library.reviews.ReviewRequest;
import kz.iitu.library.reviews.ReviewService;
import kz.iitu.library.reviews.ReviewStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Lab 13, task 2 (variant 7: review moderation check): the check is moved off the request thread; the call returns
 * at once and the log shows two thread names. Self-invocation breaks it: the same method called from another method
 * of the same class runs on the caller's thread and takes the whole delay. The executor limits are the ones in
 * application.yml (core 4, max 8, queue 50).
 */
@SpringBootTest(properties = "app.reviews.moderation-delay=600ms")
class Lab13AsyncTests {

    private static final Duration DELAY = Duration.ofMillis(600);

    @Autowired ModerationService moderation;
    @Autowired ReviewService reviewService;
    @Autowired ReviewRepository reviews;
    @Autowired BookRepository books;
    @Autowired @Qualifier("applicationTaskExecutor") Executor executor;

    @AfterEach
    void tearDown() {
        await().atMost(Duration.ofSeconds(60)).until(() -> {
            ThreadPoolTaskExecutor pool = (ThreadPoolTaskExecutor) executor;
            return pool.getActiveCount() == 0 && pool.getThreadPoolExecutor().getQueue().isEmpty();
        });
        reviews.deleteAll();
    }

    private ReviewDto newReview(String text) {
        return reviewService.add(new ReviewRequest(books.findAll().get(0).getId(), "Dana", 4, text));
    }

    @Test
    @DisplayName("the @Async call returns in a fraction of the delay and runs on an async- thread")
    void asyncReturnsAtOnceAndRunsElsewhere() {
        ReviewDto review = newReview("Honest review");
        await().until(() -> reviews.countByStatus(ReviewStatus.PENDING) == 0);

        long started = System.nanoTime();
        CompletableFuture<ModerationResult> future = moderation.check(review.id());
        long callMillis = Duration.ofNanos(System.nanoTime() - started).toMillis();
        ModerationResult result = future.join();

        assertThat(callMillis).as("the caller does not wait").isLessThan(DELAY.toMillis() / 3);
        assertThat(result.thread()).startsWith("async-").isNotEqualTo(Thread.currentThread().getName());
        assertThat(result.tookMillis()).isGreaterThanOrEqualTo(DELAY.toMillis());
        assertThat(result.status()).isEqualTo(ReviewStatus.APPROVED);
    }

    @Test
    @DisplayName("self-invocation: the same method called through this runs on the caller's thread and blocks it")
    void selfInvocationIsNotAsync() {
        ReviewDto review = newReview("Honest review");
        await().until(() -> reviews.countByStatus(ReviewStatus.PENDING) == 0);

        long started = System.nanoTime();
        ModerationResult result = moderation.checkViaSelfInvocation(review.id());
        long callMillis = Duration.ofNanos(System.nanoTime() - started).toMillis();

        assertThat(result.thread()).isEqualTo(Thread.currentThread().getName()).doesNotStartWith("async-");
        assertThat(callMillis).as("the caller waited for the whole check").isGreaterThanOrEqualTo(DELAY.toMillis());
    }

    @Test
    @DisplayName("adding a review answers at once even though the moderation takes 600 ms")
    void addDoesNotWaitForTheModeration() {
        long started = System.nanoTime();
        ReviewDto review = newReview("Another honest review");
        long millis = Duration.ofNanos(System.nanoTime() - started).toMillis();

        assertThat(millis).isLessThan(DELAY.toMillis());
        assertThat(review.status()).isEqualTo(ReviewStatus.PENDING);
    }

    @Test
    @DisplayName("the executor is the one configured: prefix async-, core 4, max 8, queue 50")
    void executorIsSizedAndNamed() {
        ThreadPoolTaskExecutor pool = (ThreadPoolTaskExecutor) executor;

        assertThat(pool.getThreadNamePrefix()).isEqualTo("async-");
        assertThat(pool.getCorePoolSize()).isEqualTo(4);
        assertThat(pool.getMaxPoolSize()).isEqualTo(8);
        assertThat(pool.getQueueCapacity()).isEqualTo(50);
    }
}
