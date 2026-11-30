package kz.iitu.library.tasks;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lab 12, task 8: an integration test against a real PostgreSQL that Testcontainers starts in Docker.
 * @ServiceConnection replaces spring.datasource.* with the container's URL, user and password, so the test does
 * not depend on the PostgreSQL installed on the developer's machine (port 5432, springlab_test): the container
 * listens on a random port and disappears when the tests end. The whole context starts; Flyway applies V1..V8
 * to the empty container database; the test writes a task through the service and reads it back.
 * disabledWithoutDocker keeps ./mvnw test green on a computer where Docker is not running (the test is skipped).
 */
@Tag("integration")
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
class TaskPostgresContainerTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired TaskService service;
    @Autowired TaskRepository repository;
    @Autowired JdbcTemplate jdbc;

    @Test
    @DisplayName("the application talks to the container: write a task, read it back, check the port")
    void writeAndReadBack() {
        Task created = service.create("Container task");
        repository.flush();

        Task found = service.get(created.getId());

        assertThat(found.getTitle()).isEqualTo("Container task");
        assertThat(found.isCompleted()).isFalse();
        // the connection really goes to the container, not to the local server on 5432
        String url = jdbc.execute((java.sql.Connection c) -> c.getMetaData().getURL());
        assertThat(url).contains(String.valueOf(postgres.getMappedPort(5432))).doesNotContain(":5432/");
        assertThat(jdbc.queryForObject("select count(*) from flyway_schema_history where version = '8'", Integer.class))
                .isEqualTo(1);
    }
}
