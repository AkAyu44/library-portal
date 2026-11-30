package kz.iitu.library.tasks;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Lab 12: the clock is a bean, so tests can replace it with a fixed one. */
@Configuration(proxyBeanMethods = false)
class TasksConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
