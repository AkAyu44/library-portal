package kz.iitu.library.reviews;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/** Lab 13: the value ReviewService.forBook returns and the cache keeps — the reviews and their average rating. */
public record BookReviews(long bookId, int count, double averageRating, List<ReviewDto> reviews)
        implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    static BookReviews of(long bookId, List<ReviewDto> reviews) {
        double average = reviews.stream().mapToInt(ReviewDto::rating).average().orElse(0);
        return new BookReviews(bookId, reviews.size(), Math.round(average * 100) / 100.0, reviews);
    }
}
