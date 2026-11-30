package kz.iitu.library.tasks;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.time.LocalDateTime;

import static org.mockito.Mockito.when;

/**
 * Lab 12, task 7: RestTestClient (Spring Framework 7). It is a fluent client over two different environments:
 * <ul>
 *   <li>MockMvcEnvironment — bindToController(...): the controller runs in a mock MVC environment, no socket
 *       and no Tomcat; the same engine as MockMvc with a client-style API. Read and create below.</li>
 *   <li>RunningServer — @SpringBootTest(RANDOM_PORT) + @AutoConfigureRestTestClient: a real Tomcat on a random
 *       port, real HTTP, the real security filter chain. It proves what the mock cannot: an anonymous call is 401.</li>
 * </ul>
 */
class TaskRestTestClientTests {

    private static Task task(long id, String title) {
        Task task = new Task(title, LocalDateTime.of(2026, 12, 1, 9, 0));
        ReflectionTestUtils.setField(task, "id", id);
        return task;
    }

    @Test
    @Tag("slice")
    @DisplayName("mock MVC environment: GET one task, status and body")
    void read_inMockMvcEnvironment() {
        TaskService service = org.mockito.Mockito.mock(TaskService.class);
        when(service.get(1L)).thenReturn(task(1, "Write"));
        RestTestClient client = RestTestClient.bindToController(new TaskController(service)).build();

        client.get().uri("/api/tasks/1").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(1)
                .jsonPath("$.title").isEqualTo("Write")
                .jsonPath("$.completed").isEqualTo(false);
    }

    @Test
    @Tag("slice")
    @DisplayName("mock MVC environment: POST creates a task, 201 with Location")
    void create_inMockMvcEnvironment() {
        TaskService service = org.mockito.Mockito.mock(TaskService.class);
        when(service.create("Deploy")).thenReturn(task(5, "Deploy"));
        RestTestClient client = RestTestClient.bindToController(new TaskController(service)).build();

        client.post().uri("/api/tasks").contentType(MediaType.APPLICATION_JSON).body("{\"title\":\"Deploy\"}")
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().valueEquals("Location", "/api/tasks/5")
                .expectBody()
                .jsonPath("$.title").isEqualTo("Deploy");
    }

    /** A real server on a random port: the same call without a session is refused by Spring Security. */
    @Tag("integration")
    @Nested
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
    @AutoConfigureRestTestClient
    class RunningServer {

        @Autowired RestTestClient client;
        @MockitoBean TaskService service;

        @Test
        @DisplayName("running server: an anonymous GET /api/tasks is 401 over real HTTP")
        void anonymous_isUnauthorized() {
            client.get().uri("/api/tasks").exchange().expectStatus().isUnauthorized();
        }
    }
}
