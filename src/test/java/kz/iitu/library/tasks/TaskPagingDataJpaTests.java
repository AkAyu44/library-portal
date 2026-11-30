package kz.iitu.library.tasks;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Lab 12, additional challenge: pagination and sorting of the task list against the real database.
 * The service is built by hand on top of the slice's repository (no controller, no Spring context for the
 * service); every test starts from an empty table, because the whole class is rolled back.
 */
@Tag("slice")
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TaskPagingDataJpaTests {

    @Autowired TaskRepository repository;

    TaskService service;

    @BeforeEach
    void setUp() {
        service = new TaskService(repository, Clock.fixed(Instant.parse("2026-12-01T09:00:00Z"), ZoneOffset.UTC));
        repository.deleteAll();
        for (String title : new String[] {"delta", "alpha", "charlie", "bravo", "echo"}) {
            service.create(title);
        }
        repository.findByTitleContainingIgnoreCase("echo").forEach(task -> task.setCompleted(true));
        repository.flush();
    }

    @Test
    @DisplayName("page boundaries: 5 tasks, size 2 gives pages of 2, 2 and 1 and a total of 3 pages")
    void pageBoundaries() {
        Page<Task> first = service.page(null, 0, 2, "id", Sort.Direction.ASC);
        Page<Task> last = service.page(null, 2, 2, "id", Sort.Direction.ASC);

        assertThat(first.getContent()).hasSize(2);
        assertThat(first.getTotalElements()).isEqualTo(5);
        assertThat(first.getTotalPages()).isEqualTo(3);
        assertThat(first.hasPrevious()).isFalse();
        assertThat(last.getContent()).hasSize(1);
        assertThat(last.hasNext()).isFalse();
    }

    @Test
    @DisplayName("a page past the end is empty, not an error, and still reports the total")
    void pagePastTheEnd_isEmpty() {
        Page<Task> beyond = service.page(null, 9, 2, "id", Sort.Direction.ASC);

        assertThat(beyond.getContent()).isEmpty();
        assertThat(beyond.getTotalElements()).isEqualTo(5);
    }

    @Test
    @DisplayName("sorting by title ascending and descending gives opposite orders")
    void sortingOrder() {
        assertThat(service.page(null, 0, 10, "title", Sort.Direction.ASC).getContent())
                .extracting(Task::getTitle).containsExactly("alpha", "bravo", "charlie", "delta", "echo");
        assertThat(service.page(null, 0, 10, "title", Sort.Direction.DESC).getContent())
                .extracting(Task::getTitle).containsExactly("echo", "delta", "charlie", "bravo", "alpha");
    }

    @Test
    @DisplayName("the completed filter pages only the matching tasks; no match gives an empty page")
    void filterAndEmptyResult() {
        assertThat(service.page(true, 0, 10, "id", Sort.Direction.ASC).getContent())
                .extracting(Task::getTitle).containsExactly("echo");
        assertThat(service.page(false, 0, 10, "id", Sort.Direction.ASC).getTotalElements()).isEqualTo(4);

        repository.deleteAll();
        Page<Task> empty = service.page(null, 0, 10, "id", Sort.Direction.ASC);
        assertThat(empty.getContent()).isEmpty();
        assertThat(empty.getTotalPages()).isZero();
    }

    @Test
    @DisplayName("invalid page parameters are rejected with the service-layer exception")
    void invalidParameters() {
        assertThatThrownBy(() -> service.page(null, -1, 10, "id", Sort.Direction.ASC))
                .isInstanceOf(InvalidPageRequestException.class).hasMessageContaining("page");
        assertThatThrownBy(() -> service.page(null, 0, 0, "id", Sort.Direction.ASC))
                .isInstanceOf(InvalidPageRequestException.class).hasMessageContaining("size");
        assertThatThrownBy(() -> service.page(null, 0, 10, "createdBy", Sort.Direction.ASC))
                .isInstanceOf(InvalidPageRequestException.class).hasMessageContaining("createdBy");
    }
}
