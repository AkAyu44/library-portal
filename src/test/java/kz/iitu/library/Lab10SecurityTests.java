package kz.iitu.library;

import jakarta.servlet.http.Cookie;
import kz.iitu.library.service.BookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lab 10: the refusals themselves. MockMvc is built here with the real filter chain and nothing else —
 * no default user and no default CSRF token, unlike the tests of labs 1–9 (LegacyLabAdmin).
 */
@SpringBootTest
class Lab10SecurityTests {

    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired BookService books;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private static String[] validBook(String title) {
        return new String[]{"title", title, "author", "Csrf Demo", "genre", "NOVEL", "year", "2020",
                "publishedOn", "2020-01-01", "available", "true"};
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder postBook(String title) {
        var request = post("/books");
        String[] fields = validBook(title);
        for (int i = 0; i < fields.length; i += 2) {
            request.param(fields[i], fields[i + 1]);
        }
        return request;
    }

    // ------------------------------------------------------------------ task 1 / task 3: who gets what

    @Test
    @DisplayName("task 1: an anonymous page request is redirected to the login page, not refused")
    void anonymousIsRedirectedToLogin() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isFound()).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/nowhere")).andExpect(status().isFound()).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("task 1: an anonymous API call gets 401 — a JSON client cannot follow a login form")
    void anonymousApiGets401() throws Exception {
        mvc.perform(get("/api/books")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "user", roles = "USER")
    @DisplayName("task 3: a USER reads the catalogue but gets 403 on /admin, on POST /books and on /nowhere")
    void userIsForbiddenWhereTheRoleIsMissing() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk());
        mvc.perform(get("/admin")).andExpect(status().isForbidden());
        mvc.perform(postBook("User book").with(csrf())).andExpect(status().isForbidden());
        mvc.perform(get("/nowhere")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = {"USER", "ADMIN"})
    @DisplayName("task 3: an ADMIN opens /admin and creates a book; /nowhere stays closed even for him")
    void adminIsAllowed() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().isOk());
        mvc.perform(postBook("Admin book").with(csrf())).andExpect(redirectedUrl("/books"));
        mvc.perform(get("/nowhere")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "user", roles = "USER")
    @DisplayName("task 3.2: @PreAuthorize refuses a USER even when no URL rule is in the way")
    void methodRuleTravelsWithTheMethod() {
        // a direct call — no HTTP request, so no URL rule ever runs; only the method rule is left
        assertThatThrownBy(() -> books.delete(999_999)).isInstanceOf(AuthorizationDeniedException.class);
        // viaProxy=false: this.delete() would skip the proxy, so the rule on deleteBulk itself must catch it
        assertThatThrownBy(() -> books.deleteBulk(List.of(999_999L), false))
                .isInstanceOf(AuthorizationDeniedException.class);
    }

    // ------------------------------------------------------------------ task 2: users in the database, BCrypt

    @Test
    @DisplayName("task 2: app_user stores 60-character BCrypt hashes; the same password gives different hashes")
    void passwordsAreStoredAsBcryptHashes() {
        Map<String, String> hashes = new java.util.HashMap<>();
        jdbc.query("select username, password_hash from app_user",
                rs -> { hashes.put(rs.getString(1), rs.getString(2)); });
        assertThat(hashes).containsKeys("user", "admin", "reader");
        assertThat(hashes.values()).allSatisfy(h -> assertThat(h).startsWith("$2a$10$").hasSize(60));
        assertThat(hashes.get("user")).isNotEqualTo(hashes.get("reader"));          // the salt differs
        assertThat(encoder.matches("user123", hashes.get("user"))).isTrue();
        assertThat(encoder.matches("user123", hashes.get("reader"))).isTrue();
        assertThat(hashes.values()).noneMatch(h -> h.contains("user123") || h.contains("{noop}"));
    }

    @Test
    @DisplayName("task 2: the real form login works for database users; wrong password and unknown user look the same")
    void formLoginAgainstTheDatabase() throws Exception {
        mvc.perform(formLogin("/login").user("user").password("user123"))
                .andExpect(authenticated().withUsername("user"))
                .andExpect(redirectedUrl("/"));
        mvc.perform(formLogin("/login").user("user").password("wrong"))
                .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
        mvc.perform(formLogin("/login").user("nobody").password("user123"))
                .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
    }

    @Test
    @DisplayName("task 2.4: enabled = false — the right password no longer signs the user in")
    void disabledUserCannotSignIn() throws Exception {
        jdbc.update("update app_user set enabled = false where username = 'reader'");
        try {
            mvc.perform(formLogin("/login").user("reader").password("user123"))
                    .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
        } finally {
            jdbc.update("update app_user set enabled = true where username = 'reader'");
        }
    }

    // ------------------------------------------------------------------ task 4: CSRF

    @Test
    @WithMockUser(username = "admin", roles = {"USER", "ADMIN"})
    @DisplayName("task 4: the same POST is refused without the token and accepted with it")
    void csrfTokenIsRequired() throws Exception {
        mvc.perform(postBook("Forged")).andExpect(status().isForbidden());
        mvc.perform(postBook("Genuine").with(csrf())).andExpect(redirectedUrl("/books"));
        mvc.perform(postBook("Bad token").with(csrf().useInvalidToken())).andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ variant 7: remember-me

    @Test
    @DisplayName("variant 7: remember-me sets a 14-day cookie, stores a row, and signs the browser in without a session")
    void rememberMeRestoresTheLogin() throws Exception {
        MvcResult login = mvc.perform(post("/login").with(csrf())
                        .param("username", "user").param("password", "user123").param("remember-me", "on"))
                .andExpect(authenticated().withUsername("user"))
                .andReturn();
        Cookie cookie = login.getResponse().getCookie("remember-me");
        assertThat(cookie).isNotNull();
        assertThat(cookie.getMaxAge()).isEqualTo(14 * 24 * 60 * 60);
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from persistent_logins where username = 'user'", Integer.class))
                .isPositive();

        // a new browser session: no JSESSIONID, only the cookie
        mvc.perform(get("/api/lab10/me").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("user"))
                .andExpect(jsonPath("$.authentication").value("RememberMeAuthenticationToken"))
                .andExpect(jsonPath("$.rememberMe").value(true));
    }
}
