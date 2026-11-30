package kz.iitu.library.tasks;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lab 12, task 6: the persistence layer only. @DataJpaTest starts the JPA slice (entities, repositories,
 * Hibernate, Flyway, the transaction manager) and nothing else: no controller, no service, no security.
 * That is why it is a slice test and not a full application test. replace = NONE keeps PostgreSQL (the
 * springlab_test database of config/application.yml) instead of swapping in an embedded one, so the SQL that
 * is tested is the SQL of production. Every test is rolled back.
 */
@Tag("slice")
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TaskRepositoryDataJpaTests {

    private static final LocalDateTime AT = LocalDateTime.of(2026, 12, 1, 9, 0);

    @Autowired TaskRepository repository;

    @Test
    @DisplayName("two saved tasks can be retrieved and keep title and completed flag")
    void saveTwo_andReadThemBack() {
        Task open = new Task("Open task", AT);
        Task done = new Task("Done task", AT);
        done.setCompleted(true);
        repository.saveAll(List.of(open, done));
        repository.flush();

        List<Task> all = repository.findAll();

        assertThat(all).extracting(Task::getTitle).contains("Open task", "Done task");
        assertThat(repository.findById(done.getId())).get()
                .satisfies(task -> {
                    assertThat(task.getTitle()).isEqualTo("Done task");
                    assertThat(task.isCompleted()).isTrue();
                    assertThat(task.getCreatedAt()).isEqualTo(AT);
                });
        assertThat(repository.findById(open.getId()).orElseThrow().isCompleted()).isFalse();
    }

    @Test
    @DisplayName("findByCompleted returns only tasks with that status")
    void findByCompleted_filters() {
        Task open = repository.save(new Task("Still open", AT));
        Task done = new Task("Already done", AT);
        done.setCompleted(true);
        repository.save(done);

        assertThat(repository.findByCompleted(true)).extracting(Task::getId).contains(done.getId())
                .doesNotContain(open.getId());
        assertThat(repository.findByCompleted(false)).extracting(Task::getId).contains(open.getId())
                .doesNotContain(done.getId());
    }

    @Test
    @DisplayName("findByTitleContainingIgnoreCase ignores the case of the fragment")
    void findByTitleFragment_ignoresCase() {
        repository.save(new Task("Write the REPORT", AT));

        assertThat(repository.findByTitleContainingIgnoreCase("report")).hasSize(1);
        assertThat(repository.findByTitleContainingIgnoreCase("nothing like this")).isEmpty();
    }
}
