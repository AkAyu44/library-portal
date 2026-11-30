package kz.iitu.library.reviews;

/** Lab 13, task 2: what the moderation decided and on which thread it ran (the evidence of the lab). */
public record ModerationResult(long reviewId, ReviewStatus status, String thread, long tookMillis) { }
