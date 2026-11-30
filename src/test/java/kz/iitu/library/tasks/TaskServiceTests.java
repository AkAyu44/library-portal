package kz.iitu.library.tasks;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Lab 12, task 3: JUnit 5 unit tests of TaskService (no Spring, no database, milliseconds).
 * The repository is a Mockito mock only because the service needs some repository; the focus here is
 * on the results and the exceptions. Task 4 (TaskServiceMockitoTests) looks at the interactions.
 */
@Tag("unit")
@ExtendWith(MockitoExtension.class)
class TaskServiceTests {

    private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

    @Mock TaskRepository repository;

    TaskService service;

    @BeforeEach
    void setUp() {
        // shared set-up: a service with a fixed clock, so createdAt can be asserted exactly
        service = new TaskService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("create stores a stripped title, an open task and the clock time")
    void create_validTitle_returnsOpenTaskWithCreationDate() {
        when(repository.save(any(Task.class))).thenAnswer(call -> call.getArgument(0));

        Task created = service.create("  Write the report  ");

        assertNotNull(created);
        assertEquals("Write the report", created.getTitle());
        assertFalse(created.isCompleted());
        assertEquals(LocalDateTime.ofInstant(NOW, ZoneOffset.UTC), created.getCreatedAt());
    }

    @Test
    @DisplayName("get returns the task the repository finds")
    void get_existingTask_returnsIt() {
        Task stored = new Task("Review", LocalDateTime.now(Clock.fixed(NOW, ZoneOffset.UTC)));
        when(repository.findById(7L)).thenReturn(Optional.of(stored));

        assertEquals("Review", service.get(7L).getTitle());
    }

    @Test
    @DisplayName("get of an unknown id throws TaskNotFoundException that carries the id")
    void get_missingTask_throwsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        TaskNotFoundException failure = assertThrows(TaskNotFoundException.class, () -> service.get(99L));

        assertEquals(99L, failure.getId());
        assertTrue(failure.getMessage().contains("99"));
    }

    @Test
    @DisplayName("setCompleted changes the flag and saves the task")
    void setCompleted_existingTask_updatesFlag() {
        Task stored = new Task("Deploy", LocalDateTime.now(Clock.fixed(NOW, ZoneOffset.UTC)));
        when(repository.findById(3L)).thenReturn(Optional.of(stored));
        when(repository.save(stored)).thenReturn(stored);

        Task updated = service.setCompleted(3L, true);

        assertTrue(updated.isCompleted());
    }

    // ---- task 9: tests added after the first JaCoCo run showed these branches uncovered ----

    @ParameterizedTest(name = "create rejects the title \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    @DisplayName("create with a null or blank title throws IllegalArgumentException and saves nothing")
    void create_blankTitle_throws(String title) {
        assertThrows(IllegalArgumentException.class, () -> service.create(title));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("setCompleted of an unknown task throws and does not save")
    void setCompleted_missingTask_throwsNotFound() {
        when(repository.findById(8L)).thenReturn(Optional.empty());

        assertThrows(TaskNotFoundException.class, () -> service.setCompleted(8L, true));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("delete of an existing task calls deleteById")
    void delete_existing_deletes() {
        when(repository.existsById(4L)).thenReturn(true);

        service.delete(4L);

        verify(repository).deleteById(4L);
    }

    @Test
    @DisplayName("delete of an unknown task throws and deletes nothing")
    void delete_missing_throwsNotFound() {
        when(repository.existsById(4L)).thenReturn(false);

        assertThrows(TaskNotFoundException.class, () -> service.delete(4L));
        verify(repository, never()).deleteById(any());
    }

    @Test
    @DisplayName("all returns what the repository holds")
    void all_returnsEverything() {
        Task one = new Task("One", LocalDateTime.now(Clock.fixed(NOW, ZoneOffset.UTC)));
        when(repository.findAll()).thenReturn(List.of(one));

        assertEquals(List.of(one), service.all());
    }

    @Test
    @DisplayName("page without a filter asks for findAll(pageable), with a filter for findByCompleted")
    void page_choosesTheQueryByFilter() {
        when(repository.findAll(any(Pageable.class))).thenReturn(Page.empty());
        when(repository.findByCompleted(eq(true), any(Pageable.class))).thenReturn(Page.empty());

        service.page(null, 0, 10, "id", Sort.Direction.ASC);
        service.page(true, 0, 10, "id", Sort.Direction.ASC);

        verify(repository).findAll(PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "id")));
        verify(repository).findByCompleted(true, PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "id")));
    }

    @ParameterizedTest(name = "page={0} size={1} sort={2}")
    @CsvSource({"-1, 10, id", "0, 0, id", "0, 51, id", "0, 10, password"})
    @DisplayName("an invalid page, size or sort key is rejected before the repository is touched")
    void page_invalidParameters_throw(int page, int size, String sort) {
        assertThrows(InvalidPageRequestException.class,
                () -> service.page(null, page, size, sort, Sort.Direction.ASC));
        verifyNoInteractions(repository);
    }
}
