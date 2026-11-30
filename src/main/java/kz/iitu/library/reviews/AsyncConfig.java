package kz.iitu.library.reviews;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Lab 13, tasks 2 and 3: @Async and @Scheduled are switched on here. The pools are sized in application.yml
 * (spring.task.execution.* for @Async, spring.task.scheduling.* for @Scheduled), not in code.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
@EnableScheduling
class AsyncConfig { }
