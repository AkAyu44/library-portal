package kz.iitu.library.reviews;

import kz.iitu.library.repository.BookRepository;
import kz.iitu.library.service.BookNotFoundException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Lab 13, variant 7: ReviewService.forBook is the cached read (Caffeine). The cache holds BookReviews — a DTO —
 * never a Review entity. Every write path evicts the book's entry: add, edit, delete, and the moderation when it
 * finishes (ModerationService). The cache key is the book id.
 */
@Service
@CacheConfig(cacheNames = ReviewService.CACHE)
public class ReviewService {

    public static final String CACHE = "reviews";

    private final ReviewRepository reviews;
    private final BookRepository books;
    private final ModerationService moderation;
    private final Clock clock;

    public ReviewService(ReviewRepository reviews, BookRepository books, ModerationService moderation, Clock clock) {
        this.reviews = reviews;
        this.books = books;
        this.moderation = moderation;
        this.clock = clock;
    }

    /** The visible reviews (not rejected) and their average. A miss runs one select; a hit runs none. */
    @Cacheable(key = "#bookId", unless = "#result == null")
    @Transactional(readOnly = true)
    public BookReviews forBook(long bookId) {
        List<ReviewDto> visible = reviews.findByBookIdAndStatusNotOrderByIdAsc(bookId, ReviewStatus.REJECTED)
                .stream().map(ReviewDto::from).toList();
        if (visible.isEmpty()) {
            requireBook(bookId);     // only an empty answer needs the second select: a miss with reviews costs one
        }
        return BookReviews.of(bookId, visible);
    }

    /** Saves the review (PENDING) and hands its id — not the entity — to the asynchronous moderation. */
    @CacheEvict(key = "#request.bookId()")
    public ReviewDto add(ReviewRequest request) {
        requireBook(request.bookId());
        Review saved = reviews.save(new Review(request.bookId(), request.reviewer().strip(), request.rating(),
                request.text().strip(), LocalDateTime.now(clock)));
        moderation.check(saved.getId());
        return ReviewDto.from(saved);
    }

    /** Edit puts the review back into the moderation queue; the entry is evicted by the book id in the result. */
    @CacheEvict(key = "#result.bookId()")
    public ReviewDto edit(long id, String text, int rating) {
        Review review = find(id);
        review.setText(text.strip());
        review.setRating(rating);
        review.setStatus(ReviewStatus.PENDING);
        ReviewDto saved = ReviewDto.from(reviews.save(review));
        moderation.check(id);
        return saved;
    }

    @CacheEvict(key = "#result.bookId()")
    public ReviewDto delete(long id) {
        Review review = find(id);
        reviews.delete(review);
        return ReviewDto.from(review);
    }

    public Review find(long id) {
        return reviews.findById(id).orElseThrow(() -> new ReviewNotFoundException(id));
    }

    private void requireBook(long bookId) {
        if (!books.existsById(bookId)) {
            throw new BookNotFoundException(bookId);
        }
    }
}
