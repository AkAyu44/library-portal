package kz.iitu.library.tasks;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Lab 12: the business logic the unit tests (task 3), the Mockito tests (task 4) and the coverage report
 * (task 9) look at. The Clock is injected so a test can fix "now"; the repository is injected through the
 * constructor so a test can replace it with a mock.
 */
@Service
@Transactional(readOnly = true)
public class TaskService {

    public static final int MAX_PAGE_SIZE = 50;
    /** Sort keys the list accepts: anything else would reach the database as an unknown property. */
    public static final Set<String> SORTABLE = Set.of("id", "title", "completed", "createdAt");

    private final TaskRepository repository;
    private final Clock clock;

    public TaskService(TaskRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public Task create(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("A task needs a title");
        }
        return repository.save(new Task(title.strip(), LocalDateTime.now(clock)));
    }

    public Task get(long id) {
        return repository.findById(id).orElseThrow(() -> new TaskNotFoundException(id));
    }

    public List<Task> all() {
        return repository.findAll();
    }

    /** Additional challenge: a validated, paged, sorted and optionally filtered list. */
    public Page<Task> page(Boolean completed, int page, int size, String sortBy, Sort.Direction direction) {
        if (page < 0) {
            throw new InvalidPageRequestException("page must be 0 or greater, got " + page);
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidPageRequestException("size must be between 1 and " + MAX_PAGE_SIZE + ", got " + size);
        }
        if (!SORTABLE.contains(sortBy)) {
            throw new InvalidPageRequestException("cannot sort by '" + sortBy + "'; allowed: " + SORTABLE);
        }
        PageRequest request = PageRequest.of(page, size, Sort.by(direction, sortBy));
        return completed == null ? repository.findAll(request) : repository.findByCompleted(completed, request);
    }

    @Transactional
    public Task setCompleted(long id, boolean completed) {
        Task task = get(id);
        task.setCompleted(completed);
        return repository.save(task);
    }

    @Transactional
    public void delete(long id) {
        if (!repository.existsById(id)) {
            throw new TaskNotFoundException(id);
        }
        repository.deleteById(id);
    }
}
