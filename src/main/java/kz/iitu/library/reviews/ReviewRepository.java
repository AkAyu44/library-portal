package kz.iitu.library.reviews;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    /** The visible reviews of a book: everything the moderation has not rejected, oldest first. */
    List<Review> findByBookIdAndStatusNotOrderByIdAsc(Long bookId, ReviewStatus excluded);

    /** The weekly digest counts what arrived since the previous one. */
    long countByCreatedAtAfter(LocalDateTime since);

    long countByStatus(ReviewStatus status);
}
