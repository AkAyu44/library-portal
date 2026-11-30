package kz.iitu.reactive;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.Map;

/**
 * Lab 13, task 5 (variant 7: delay 300 ms). The same wait three ways:
 * /slow     — Mono.delay: no thread waits; a timer fires after 300 ms and the event loop is free in between;
 * /blocking — Thread.sleep on the event loop: the mistake of pasting blocking code into a reactive application;
 * /fixed    — the same sleep moved to Schedulers.boundedElastic(), Reactor's pool for unavoidable blocking calls.
 */
@RestController
class SlowReactiveController {

    private static final long DELAY_MS = 300;

    @GetMapping("/slow")
    Mono<Map<String, Object>> slow() {
        return Mono.delay(Duration.ofMillis(DELAY_MS))                   // no thread waits
                .map(tick -> Map.of("ok", true, "thread", Thread.currentThread().getName()));
    }

    @GetMapping("/blocking")                                              // the mistake
    Mono<Map<String, Object>> blocking() throws InterruptedException {
        Thread.sleep(DELAY_MS);                                           // blocks the event loop
        return Mono.just(Map.of("ok", true, "thread", Thread.currentThread().getName()));
    }

    @GetMapping("/fixed")
    Mono<Map<String, Object>> fixed() {
        return Mono.fromCallable(() -> {
                    Thread.sleep(DELAY_MS);
                    return Map.<String, Object>of("ok", true, "thread", Thread.currentThread().getName());
                })
                .subscribeOn(Schedulers.boundedElastic());
    }
}
