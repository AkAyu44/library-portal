package kz.iitu.library.tasks;

import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Locale;

/**
 * Lab 12: REST controller of the task-management API. It only translates HTTP to the service and back,
 * which is why a @WebMvcTest with a mocked TaskService is enough to test it.
 * Errors become problem details in ApiExceptionHandler (404 for a missing task, 400 for a bad request).
 */
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService service;

    public TaskController(TaskService service) {
        this.service = service;
    }

    @GetMapping
    public TaskPage list(@RequestParam(required = false) Boolean completed,
                         @RequestParam(defaultValue = "0") int page,
                         @RequestParam(defaultValue = "10") int size,
                         @RequestParam(defaultValue = "id") String sort,
                         @RequestParam(defaultValue = "asc") String direction) {
        return TaskPage.from(service.page(completed, page, size, sort, direction(direction)));
    }

    @GetMapping("/{id}")
    public TaskResponse get(@PathVariable long id) {
        return TaskResponse.from(service.get(id));
    }

    @PostMapping
    public ResponseEntity<TaskResponse> create(@Valid @RequestBody TaskRequest request) {
        TaskResponse created = TaskResponse.from(service.create(request.title()));
        return ResponseEntity.created(URI.create("/api/tasks/" + created.id())).body(created);
    }

    /** Update the completion status; PATCH because only one field of the resource changes. */
    @PatchMapping("/{id}/completed")
    public TaskResponse complete(@PathVariable long id, @RequestParam(defaultValue = "true") boolean value) {
        return TaskResponse.from(service.setCompleted(id, value));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    private static Sort.Direction direction(String text) {
        return Sort.Direction.fromOptionalString(text.toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new InvalidPageRequestException("direction must be asc or desc, got '" + text + "'"));
    }
}
