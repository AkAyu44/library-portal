package kz.iitu.library.reviews;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Lab 13: one review as the API returns it and as the cache stores it (Serializable, so Redis could hold it too). */
public record ReviewDto(Long id, Long bookId, String reviewer, int rating, String text, ReviewStatus status,
                        LocalDateTime createdAt) implements Serializable {

    static ReviewDto from(Review review) {
        return new ReviewDto(review.getId(), review.getBookId(), review.getReviewer(), review.getRating(),
                review.getText(), review.getStatus(), review.getCreatedAt());
    }
}
