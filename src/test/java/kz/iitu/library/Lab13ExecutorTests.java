package kz.iitu.library;

import kz.iitu.library.reviews.Lab13Controller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lab 13, defence question 3: core-size 4, max-size 8, queue-capacity 50. A pool starts a new thread for a task only
 * while it has fewer than core threads; after that tasks queue, and only when the queue is full does it grow towards
 * max. Threads of a pool stay alive after a burst, so every test gets a fresh application context, otherwise the
 * second burst would meet the threads of the first.
 */
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class Lab13ExecutorTests {

    @Autowired Lab13Controller lab13;

    @Test
    @DisplayName("55 slow tasks at once: 5 threads run, 50 wait in the queue, none is rejected")
    void fiftyFiveTasks() {
        Map<String, Object> state = lab13.flood(55, 1);

        assertThat(state).containsEntry("rejected", 0)
                .containsEntry("poolSizeNow", 5)
                .containsEntry("queuedNow", 50);
    }

    @Test
    @DisplayName("60 slow tasks at once: 8 threads, 50 queued, the last 2 are rejected")
    void sixtyTasksOverflow() {
        Map<String, Object> state = lab13.flood(60, 1);

        assertThat(state).containsEntry("rejected", 2)
                .containsEntry("poolSizeNow", 8)
                .containsEntry("queuedNow", 50);
    }
}
