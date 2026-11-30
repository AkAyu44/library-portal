package kz.iitu.library.tasks;

import org.springframework.data.domain.Page;

import java.util.List;

/** Lab 12, additional challenge: the paged list with only the numbers a client needs. */
public record TaskPage(List<TaskResponse> items, int page, int size, long totalElements, int totalPages) {

    public static TaskPage from(Page<Task> page) {
        return new TaskPage(page.getContent().stream().map(TaskResponse::from).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
