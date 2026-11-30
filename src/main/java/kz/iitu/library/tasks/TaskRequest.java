package kz.iitu.library.tasks;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Lab 12: the body of POST /api/tasks. */
public record TaskRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 120, message = "must be at most 120 characters")
        String title) { }
