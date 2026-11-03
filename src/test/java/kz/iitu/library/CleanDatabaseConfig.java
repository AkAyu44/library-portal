package kz.iitu.library;

import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Lab 9: before lab 9 Hibernate recreated the test schema (ddl-auto: create); now Flyway owns it,
 * so every test context drops what the previous run left and applies V1..Vn again.
 * A plain @Configuration under kz.iitu.library is picked up by the component scan of every @SpringBootTest.
 */
@Configuration(proxyBeanMethods = false)
class CleanDatabaseConfig {

    @Bean
    FlywayMigrationStrategy cleanThenMigrate() {
        return flyway -> {
            flyway.clean();
            flyway.migrate();
        };
    }
}
