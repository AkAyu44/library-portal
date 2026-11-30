package kz.iitu.library.tasks;

import java.time.LocalDateTime;

/** Lab 12: what the API returns; the entity never leaves the service layer. */
public record TaskResponse(Long id, String title, boolean completed, LocalDateTime createdAt) {

    public static TaskResponse from(Task task) {
        return new TaskResponse(task.getId(), task.getTitle(), task.isCompleted(), task.getCreatedAt());
    }
}
