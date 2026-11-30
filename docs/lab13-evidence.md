# Lab 13 evidence: variant 7

Machine: Windows 11, Intel Core i5-11400H (6 cores, 12 logical processors), Java 25, Spring Boot 4.1.1, oha 1.17.0.
The slow endpoint waits 300 ms. Every run: warm-up of 500 requests at 50 concurrent (discarded), then
`oha -n 2000 -c 200 --no-tui <url>`. Raw output: `docs/lab13/out/perf-*.json`, produced by `docs/lab13/perf.sh`.

| Configuration | Concurrency | req/s | p50, ms | p99, ms | Errors |
|---|---|---|---|---|---|
| MVC, platform threads (pool of 25) | 200 | 82.5 | 2721 | 3648 | 0 |
| MVC, virtual threads | 200 | 595.4 | 303 | 832 | 0 |
| WebFlux, Mono.delay | 200 | 647.1 | 303 | 349 | 0 |
| WebFlux, Thread.sleep on the event loop | 200 | 39.7 | 4527 | 24734 | 0 |
| WebFlux, sleep on boundedElastic | 200 | 331.1 | 599 | 1505 | 0 |

## The ceiling from Little's law, computed before the run

Throughput cannot exceed (threads that can wait at once) / (time each request holds one) = 25 / 0.300 s = **83.3 req/s** for the Tomcat pool of 25. I wrote that number down before I started the server. The measurement was 82.5 req/s, 99 % of it.

| Configuration | Threads that can wait | Ceiling, req/s | Measured, req/s | Share of ceiling |
|---|---|---|---|---|
| MVC, platform threads (pool of 25) | 25 (Tomcat threads) | 83 | 82.5 | 99 % |
| MVC, virtual threads | 200 (one virtual thread per request) | 667 | 595.4 | 89 % |
| WebFlux, Mono.delay | 200 (no thread waits) | 667 | 647.1 | 97 % |
| WebFlux, Thread.sleep on the event loop | 12 (event-loop threads) | 40 | 39.7 | 99 % |
| WebFlux, sleep on boundedElastic | 120 (boundedElastic cap (10 x CPUs)) | 400 | 331.1 | 83 % |

## Why the numbers look like this

1. With 25 Tomcat threads and a 300 ms wait the ceiling is 83 req/s, I measured 82.5, so the other 175 of the 200 clients were simply queueing: 200 requests in flight divided by 82.5 req/s is 2.42 s, and the measured average latency was 2.32 s.
2. Virtual threads take the pool out of the picture, because all 200 requests can now wait at the same time; the ceiling becomes 200 / 0.3 = 667 req/s and I got 595 (89 %), with a p50 of 303 ms, which is the sleep itself.
3. WebFlux with `Mono.delay` reached 647 req/s (97 % of the same ceiling) and the tightest tail of the five runs (p99 349 ms), because no thread waits: a timer fires after 300 ms and the event loop is free in between.
4. `Thread.sleep` on the event loop turns the 12 event-loop threads into 12 waiting threads, so Little's law predicts 12 / 0.3 = 40 req/s and I measured 39.7.
5. `boundedElastic` brings the ceiling back up to its own cap of 120 threads, 120 / 0.3 = 400 req/s, but it is still a pool, so with 200 requests in flight some wait for a free thread, and I got 331 req/s (83 % of that cap).

## What surprised me

The blocking WebFlux run was worse than its throughput suggests: p50 was 4.5 s but p99 was 24.7 s and the slowest request took 33.5 s. Netty pins each connection to one event loop, so 200 connections split into about 17 per loop (I counted the loops: 120 requests were served by `reactor-http-nio-1` to `-12`, ten each), and a loop that is asleep cannot serve the 17 connections queued behind its current request. A pool shares its queue, an event loop does not, which is why the tail is so much longer than the average.

I expected the virtual-thread run to reach the ceiling of 667 req/s and it stopped at 89 %. The run lasts only 3.4 s, and its p99 of 832 ms shows that the first requests paid for creating threads and for the JIT; with a longer run the share would be higher, so I report the number I measured under the stated command and do not tune the run to get closer.

## What limits each configuration now

* Platform threads: the Tomcat pool (25).
* Virtual threads: the 200 concurrent requests of the load generator; with a real `select` instead of a sleep the limit would be the Hikari pool (10 connections by default, 10 / 0.3 = 33 req/s if the query held a connection for the whole 300 ms), and PostgreSQL after that.
* WebFlux, `Mono.delay`: the load generator again.
* WebFlux, blocking: the 12 event-loop threads.
* WebFlux, `boundedElastic`: the cap of 120 threads of that scheduler.
