package kz.iitu.library;

import kz.iitu.library.repository.BookRepository;
import kz.iitu.library.reviews.ReviewRepository;
import kz.iitu.library.reviews.ReviewStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Duration;

import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lab 13: the review API and the measurement endpoints through the real filter chain, and the check that the
 * /api/slow endpoint of task 4 is NOT in the merged application (it exists only in the perf profile).
 */
@SpringBootTest(properties = "app.reviews.moderation-delay=100ms")
class Lab13ApiTests {

    @Autowired WebApplicationContext context;
    @Autowired ReviewRepository reviews;
    @Autowired BookRepository books;
    MockMvc mvc;
    long bookId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        bookId = books.findAll().get(0).getId();
        reviews.deleteAll();
    }

    @AfterEach
    void tearDown() {
        await().atMost(Duration.ofSeconds(10)).until(() -> reviews.countByStatus(ReviewStatus.PENDING) == 0);
        reviews.deleteAll();
    }

    @Test
    @DisplayName("/api/slow is not public in the merged application: anonymous 401, signed in 404 (no controller)")
    void slowEndpointIsNotMerged() throws Exception {
        mvc.perform(get("/api/slow")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("signed in, /api/slow does not exist without the perf profile")
    void slowEndpointDoesNotExist() throws Exception {
        mvc.perform(get("/api/slow")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("POST /api/reviews answers 201 with a PENDING review; an invalid body is 400; an unknown book is 404")
    void createReview() throws Exception {
        String body = "{\"bookId\":" + bookId + ",\"reviewer\":\"Dana\",\"rating\":5,\"text\":\"Superb\"}";
        mvc.perform(post("/api/reviews").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mvc.perform(post("/api/reviews").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":" + bookId + ",\"reviewer\":\"\",\"rating\":9,\"text\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.rating").value("from 1 to 5"));

        mvc.perform(post("/api/reviews").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":987654,\"reviewer\":\"Dana\",\"rating\":5,\"text\":\"Ghost\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("GET /api/lab13/read shows 1 SQL statement for a miss and 0 for a hit")
    void readShowsTheSqlCount() throws Exception {
        mvc.perform(post("/api/reviews").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookId\":" + bookId + ",\"reviewer\":\"Dana\",\"rating\":5,\"text\":\"Fine\"}"));

        mvc.perform(get("/api/lab13/read/" + bookId)).andExpect(jsonPath("$.sqlStatements").value(1));
        mvc.perform(get("/api/lab13/read/" + bookId)).andExpect(jsonPath("$.sqlStatements").value(0))
                .andExpect(jsonPath("$.source").value("cache (no SQL)"));
        mvc.perform(get("/api/lab13/cache")).andExpect(jsonPath("$.cacheNames[0]").value("reviews"));
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("moderate: async answers 202 at once, self takes the delay, an unknown id is 404, a wrong mode is 400")
    void moderateModes() throws Exception {
        mvc.perform(post("/api/reviews").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookId\":" + bookId + ",\"reviewer\":\"Dana\",\"rating\":5,\"text\":\"Fine\"}"));
        long id = reviews.findAll().get(0).getId();
        await().until(() -> reviews.countByStatus(ReviewStatus.PENDING) == 0);

        mvc.perform(post("/api/reviews/" + id + "/moderate").with(csrf()).param("mode", "async"))
                .andExpect(status().isAccepted());
        mvc.perform(post("/api/reviews/" + id + "/moderate").with(csrf()).param("mode", "self"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ranOn").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.startsWith("async-"))));
        mvc.perform(post("/api/reviews/999999/moderate").with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post("/api/reviews/" + id + "/moderate").with(csrf()).param("mode", "sideways"))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/reviews/" + id).with(csrf())).andExpect(status().isNoContent());
    }
}
