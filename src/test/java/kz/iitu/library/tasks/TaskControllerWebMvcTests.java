package kz.iitu.library.tasks;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lab 12, task 5: the web layer only. @WebMvcTest(TaskController.class) starts MVC, the JSON converters and the
 * @RestControllerAdvice, but no repository, no database and no security filter chain; TaskService is a mock.
 */
@Tag("slice")
@WebMvcTest(TaskController.class)
@AutoConfigureMockMvc(addFilters = false)
class TaskControllerWebMvcTests {

    @Autowired MockMvc mvc;
    @MockitoBean TaskService service;

    private static Task task(long id, String title, boolean completed) {
        Task task = new Task(title, LocalDateTime.of(2026, 12, 1, 9, 0));
        org.springframework.test.util.ReflectionTestUtils.setField(task, "id", id);
        task.setCompleted(completed);
        return task;
    }

    @Test
    @DisplayName("GET /api/tasks returns a page with the JSON fields of every task")
    void list_returnsPage() throws Exception {
        List<Task> content = List.of(task(1, "Write", false), task(2, "Test", true));
        when(service.page(isNull(), eq(0), eq(10), eq("id"), eq(org.springframework.data.domain.Sort.Direction.ASC)))
                .thenReturn(new PageImpl<>(content, org.springframework.data.domain.PageRequest.of(0, 10), 2));

        mvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].title").value("Write"))
                .andExpect(jsonPath("$.items[1].completed").value(true))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("GET /api/tasks/{id} returns the task")
    void get_existing() throws Exception {
        when(service.get(1L)).thenReturn(task(1, "Write", false));

        mvc.perform(get("/api/tasks/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Write"))
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    @DisplayName("GET /api/tasks/{id} of a task that does not exist is a 404 problem detail")
    void get_missing_is404() throws Exception {
        when(service.get(99L)).thenThrow(new TaskNotFoundException(99L));

        mvc.perform(get("/api/tasks/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Task not found"))
                .andExpect(jsonPath("$.taskId").value(99));
    }

    @Test
    @DisplayName("POST /api/tasks creates a task: 201, Location and the body")
    void create_returns201() throws Exception {
        when(service.create("Deploy")).thenReturn(task(5, "Deploy", false));

        mvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Deploy\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/tasks/5"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.title").value("Deploy"));
    }

    @Test
    @DisplayName("POST /api/tasks with a blank title is a 400 with the field error")
    void create_blankTitle_is400() throws Exception {
        mvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("must not be blank"));
    }

    // ---- task 9 and the additional challenge: branches the first JaCoCo run showed as untested ----

    @Test
    @DisplayName("POST /api/tasks with a title over 120 characters is a 400")
    void create_tooLongTitle_is400() throws Exception {
        String body = "{\"title\":\"" + "x".repeat(121) + "\"}";

        mvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("must be at most 120 characters"));
    }

    @Test
    @DisplayName("PATCH /api/tasks/{id}/completed passes the flag to the service")
    void complete_updatesStatus() throws Exception {
        when(service.setCompleted(2L, true)).thenReturn(task(2, "Test", true));

        mvc.perform(patch("/api/tasks/2/completed").param("value", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true));
    }

    @Test
    @DisplayName("PATCH of a task that does not exist is a 404")
    void complete_missing_is404() throws Exception {
        when(service.setCompleted(77L, true)).thenThrow(new TaskNotFoundException(77L));

        mvc.perform(patch("/api/tasks/77/completed"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/tasks/{id} answers 204 with no body")
    void delete_existing_is204() throws Exception {
        mvc.perform(delete("/api/tasks/3"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(service).delete(3L);
    }

    @Test
    @DisplayName("DELETE of a task that does not exist is a 404")
    void delete_missing_is404() throws Exception {
        doThrow(new TaskNotFoundException(3L)).when(service).delete(3L);

        mvc.perform(delete("/api/tasks/3"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/tasks passes the query parameters to the service")
    void list_passesParameters() throws Exception {
        when(service.page(eq(true), eq(2), eq(5), eq("title"), eq(Sort.Direction.DESC)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(2, 5), 0));

        mvc.perform(get("/api/tasks").param("completed", "true").param("page", "2").param("size", "5")
                        .param("sort", "title").param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.size").value(5));
    }

    @Test
    @DisplayName("a service-layer InvalidPageRequestException is mapped to 400 with its message")
    void list_serviceRejectsPage_is400() throws Exception {
        when(service.page(any(), anyInt(), anyInt(), anyString(), any()))
                .thenThrow(new InvalidPageRequestException("size must be between 1 and 50, got 500"));

        mvc.perform(get("/api/tasks").param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"))
                .andExpect(jsonPath("$.detail").value("size must be between 1 and 50, got 500"));
    }

    @Test
    @DisplayName("an unknown direction is rejected by the controller as 400")
    void list_unknownDirection_is400() throws Exception {
        mvc.perform(get("/api/tasks").param("direction", "sideways"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("direction must be asc or desc, got 'sideways'"));
    }

    @Test
    @DisplayName("a page parameter that is not a number is a 400")
    void list_pageNotANumber_is400() throws Exception {
        mvc.perform(get("/api/tasks").param("page", "first"))
                .andExpect(status().isBadRequest());
    }
}
