package kz.iitu.library.perf;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Lab 13, task 4: an endpoint that does nothing but wait, so that the measurement isolates the effect of the
 * threads. It exists ONLY in the "perf" profile (together with the security rule that opens it, PerfSecurity),
 * so no merged or production run can have a public /api/slow.
 * The delay (variant 7: 300 ms) is a property; the response echoes the thread, which shows which kind served it.
 */
@RestController
@Profile("perf")
class SlowController {

    private final long delayMillis;

    SlowController(@Value("${app.perf.delay-ms:300}") long delayMillis) {
        this.delayMillis = delayMillis;
    }

    @GetMapping("/api/slow")
    Map<String, Object> slow() throws InterruptedException {
        Thread.sleep(delayMillis);
        return Map.of("ok", true, "thread", Thread.currentThread().toString());
    }
}
