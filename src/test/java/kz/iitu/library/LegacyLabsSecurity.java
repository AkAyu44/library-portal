package kz.iitu.library;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

/** Lab 10: a CSRF token on every MockMvc request of the lab 1–9 tests (see LegacyLabAdmin). */
@TestConfiguration(proxyBeanMethods = false)
class LegacyLabsSecurity {

    @Bean
    MockMvcBuilderCustomizer csrfOnEveryRequest() {
        // the post-processors of the default request are merged into every performed request
        return builder -> builder.defaultRequest(MockMvcRequestBuilders.get("/").with(csrf()));
    }
}
