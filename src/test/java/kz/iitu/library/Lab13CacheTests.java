package kz.iitu.library;

import kz.iitu.library.persistence.SqlRecorder;
import kz.iitu.library.repository.BookRepository;
import kz.iitu.library.reviews.BookReviews;
import kz.iitu.library.reviews.ReviewDto;
import kz.iitu.library.reviews.ReviewRepository;
import kz.iitu.library.reviews.ReviewRequest;
import kz.iitu.library.reviews.ReviewService;
import kz.iitu.library.reviews.ReviewStatus;
import kz.iitu.library.service.BookNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;

import java.io.Serializable;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/**
 * Lab 13, task 1 (variant 7: ReviewService.forBook, Caffeine): the second read of the same book runs no SQL, every
 * write path evicts, the cache holds a DTO and the entry is visible from outside. The SQL is counted with the
 * SqlRecorder of lab 8, so "the second request logs nothing" is a number, not a feeling.
 */
@SpringBootTest(properties = "app.reviews.moderation-delay=100ms")
class Lab13CacheTests {

    @Autowired ReviewService service;
    @Autowired ReviewRepository reviews;
    @Autowired BookRepository books;
    @Autowired CacheManager caches;

    long bookId;

    @BeforeEach
    void setUp() {
        bookId = books.findAll().get(0).getId();
        reviews.deleteAll();
        caches.getCache(ReviewService.CACHE).clear();
    }

    @AfterEach
    void tearDown() {
        // the async moderation may still be writing: wait until nothing is PENDING before the next test
        await().until(() -> reviews.countByStatus(ReviewStatus.PENDING) == 0);
        reviews.deleteAll();
    }

    /** How many SQL statements Hibernate sent while this call ran. */
    private static <T> int sqlOf(Callable<T> call) throws Exception {
        SqlRecorder.start();
        try {
            call.call();
        } catch (Exception | Error failure) {
            SqlRecorder.stop();
            throw failure;
        }
        return SqlRecorder.stop().size();
    }

    private ReviewRequest request(String text) {
        return new ReviewRequest(bookId, "Aigerim", 5, text);
    }

    @Test
    @DisplayName("the first read runs one select, the second runs none")
    void secondReadHitsTheCache() throws Exception {
        service.add(request("Something to read"));
        await().until(() -> reviews.countByStatus(ReviewStatus.PENDING) == 0);
        caches.getCache(ReviewService.CACHE).clear();

        assertThat(sqlOf(() -> service.forBook(bookId))).isEqualTo(1);
        assertThat(sqlOf(() -> service.forBook(bookId))).isZero();
        assertThat(service.forBook(bookId)).isSameAs(service.forBook(bookId));
    }

    @Test
    @DisplayName("adding a review evicts: the next read selects again and sees the new review")
    void addEvicts() throws Exception {
        service.forBook(bookId);
        service.add(request("A fine book"));

        assertThat(sqlOf(() -> service.forBook(bookId))).isEqualTo(1);
        assertThat(service.forBook(bookId).count()).isEqualTo(1);
    }

    @Test
    @DisplayName("editing a review evicts the entry of its book")
    void editEvicts() throws Exception {
        ReviewDto created = service.add(request("First text"));
        await().until(() -> reviews.countByStatus(ReviewStatus.PENDING) == 0);
        service.forBook(bookId);
        assertThat(sqlOf(() -> service.forBook(bookId))).isZero();

        service.edit(created.id(), "Second text", 4);

        assertThat(sqlOf(() -> service.forBook(bookId))).isEqualTo(1);
        assertThat(service.forBook(bookId).reviews()).extracting(ReviewDto::text).contains("Second text");
    }

    @Test
    @DisplayName("deleting a review evicts too")
    void deleteEvicts() throws Exception {
        ReviewDto created = service.add(request("Short-lived"));
        await().until(() -> reviews.countByStatus(ReviewStatus.PENDING) == 0);
        service.forBook(bookId);

        service.delete(created.id());

        // an empty answer needs one more select (is there such a book at all?), so "at least one"
        assertThat(sqlOf(() -> service.forBook(bookId))).isGreaterThanOrEqualTo(1);
        assertThat(service.forBook(bookId).count()).isZero();
    }

    @Test
    @DisplayName("the moderation, when it finishes, evicts as well: PENDING becomes APPROVED in the next read")
    void moderationEvicts() {
        service.add(request("Clear and honest"));
        assertThat(service.forBook(bookId).reviews().get(0).status()).isEqualTo(ReviewStatus.PENDING);

        // No reads while waiting: a read already in flight when the moderation commits could put the old value back
        // after the eviction (the classic cache-aside race, described in the report). Wait for the eviction itself.
        await().until(() -> caches.getCache(ReviewService.CACHE).get(bookId) == null);

        assertThat(service.forBook(bookId).reviews().get(0).status()).isEqualTo(ReviewStatus.APPROVED);
    }

    @Test
    @DisplayName("a rejected review disappears from the cached read")
    void rejectedReviewIsHidden() {
        service.add(request("buy now at http://spam.example"));

        // wait on the database, not on forBook: polling the cached read while the moderation commits is what could race
        await().until(() -> reviews.countByStatus(ReviewStatus.REJECTED) == 1);

        assertThat(service.forBook(bookId).count()).isZero();
    }

    @Test
    @DisplayName("the cache holds a Serializable DTO, never the JPA entity")
    void cachesTheDto() {
        service.add(request("Cached as a DTO"));
        service.forBook(bookId);

        Object cached = ((CaffeineCache) caches.getCache(ReviewService.CACHE)).getNativeCache().asMap().get(bookId);

        assertThat(cached).isInstanceOf(BookReviews.class).isInstanceOf(Serializable.class);
        assertThat(((BookReviews) cached).reviews()).allSatisfy(dto -> assertThat(dto).isInstanceOf(ReviewDto.class));
    }

    @Test
    @DisplayName("the entry is visible from outside: key, statistics and the configured cache name")
    void cacheIsVisible() {
        service.forBook(bookId);
        service.forBook(bookId);

        CaffeineCache cache = (CaffeineCache) caches.getCache(ReviewService.CACHE);
        assertThat(cache.getNativeCache().asMap().keySet()).containsExactly(bookId);
        assertThat(cache.getNativeCache().stats().hitCount()).isGreaterThanOrEqualTo(1);
        assertThat(caches.getCacheNames()).containsExactly("reviews");
    }

    @Test
    @DisplayName("an unknown book is a BookNotFoundException and nothing is cached for it")
    void unknownBookIsNotCached() {
        assertThatThrownBy(() -> service.forBook(987_654L)).isInstanceOf(BookNotFoundException.class);

        assertThat(((CaffeineCache) caches.getCache(ReviewService.CACHE)).getNativeCache().asMap()).isEmpty();
    }
}
