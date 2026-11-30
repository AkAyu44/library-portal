package kz.iitu.library.reviews;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Lab 13, variant 7: a review of a book, table "reviews" (V9). The entity never goes into the cache and never
 * leaves the service: the cache holds ReviewDto, which has no lazy state and survives serialisation.
 */
@Entity
@Table(name = "reviews")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "book_id", nullable = false)
    private Long bookId;

    @Column(nullable = false, length = 80)
    private String reviewer;

    @Column(nullable = false)
    private short rating;

    @Column(name = "body", nullable = false, length = 1000)
    private String text;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReviewStatus status = ReviewStatus.PENDING;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected Review() { }

    public Review(Long bookId, String reviewer, int rating, String text, LocalDateTime createdAt) {
        this.bookId = bookId;
        this.reviewer = reviewer;
        this.rating = (short) rating;
        this.text = text;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getBookId() { return bookId; }
    public String getReviewer() { return reviewer; }
    public int getRating() { return rating; }
    public String getText() { return text; }
    public ReviewStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setText(String text) { this.text = text; }
    public void setRating(int rating) { this.rating = (short) rating; }
    public void setStatus(ReviewStatus status) { this.status = status; }
}
