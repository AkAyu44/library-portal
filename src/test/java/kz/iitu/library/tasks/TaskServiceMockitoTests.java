package kz.iitu.library.tasks;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Lab 12, task 4: Mockito. TaskRepository is mocked, stubbed with when(...).thenReturn(...), and the tests
 * verify the interactions: save is called when a task is created, findById when one is retrieved.
 */
@Tag("unit")
@ExtendWith(MockitoExtension.class)
class TaskServiceMockitoTests {

    @Mock TaskRepository repository;
    @Mock Clock clock;
    @InjectMocks TaskService service;

    @Test
    @DisplayName("create calls repository.save exactly once with the new task")
    void create_savesTheTask() {
        when(clock.instant()).thenReturn(java.time.Instant.parse("2026-12-01T09:00:00Z"));
        when(clock.getZone()).thenReturn(java.time.ZoneOffset.UTC);
        when(repository.save(any(Task.class))).thenAnswer(call -> call.getArgument(0));

        service.create("Plan the sprint");

        ArgumentCaptor<Task> saved = ArgumentCaptor.forClass(Task.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getTitle()).isEqualTo("Plan the sprint");
        assertThat(saved.getValue().isCompleted()).isFalse();
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("get calls repository.findById with the requested id")
    void get_askesTheRepositoryById() {
        Task stored = new Task("Read", LocalDateTime.of(2026, 12, 1, 9, 0));
        ReflectionTestUtils.setField(stored, "id", 5L);
        when(repository.findById(5L)).thenReturn(Optional.of(stored));

        Task found = service.get(5L);

        assertThat(found).isSameAs(stored);
        verify(repository).findById(5L);
    }

    @Test
    @DisplayName("an empty Optional from the repository becomes a clear not-found exception")
    void get_emptyOptional_isNotFound() {
        when(repository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(404L))
                .isInstanceOf(TaskNotFoundException.class)
                .hasMessage("Task 404 does not exist");
        verify(repository).findById(404L);
        verify(repository, never()).save(any());
    }
}
