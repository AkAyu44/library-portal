package kz.iitu.library.reviews;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Lab 13: the body of POST /api/reviews. */
public record ReviewRequest(
        @NotNull(message = "must be given") Long bookId,
        @NotBlank(message = "must not be blank") @Size(max = 80, message = "at most 80 characters") String reviewer,
        @Min(value = 1, message = "from 1 to 5") @Max(value = 5, message = "from 1 to 5") int rating,
        @NotBlank(message = "must not be blank") @Size(max = 1000, message = "at most 1000 characters") String text) { }
