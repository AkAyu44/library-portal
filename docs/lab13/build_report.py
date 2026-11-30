"""Builds the report of laboratory work 13 (RWPSF 3305) from the project sources and docs/lab13.

Run from any directory:  python docs/lab13/build_report.py
Listings are read from the real source files, figures are the captures in docs/lab13/img (shots.py, evidence.py),
numbers come from docs/lab13/out (probe.sh, perf.sh, mvn test) and from docs/lab13-evidence.md.
"""
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
sys.path.insert(0, r'C:\Users\kuatw\.claude\skills\lab-title-page')
from report_kit import Kit, ROOT  # noqa: E402
from title_page import new_report  # noqa: E402

LAB = ROOT / 'docs' / 'lab13'
TITLE = 'Laboratory Work 13. Asynchrony, Scheduling and Caching'

doc = new_report(
    discipline='RWPSF 3305 – Web Application Development with Spring Framework',
    lab=TITLE,
    subtitle='Spring Cache (Caffeine) · @Async · @Scheduled · virtual threads · WebFlux',
    date='30 November 2026',
    extras=[('Lecturer', 'Yestay Mergengali, Senior Lector'),
            ('Individual variant', '7: ReviewService.forBook with Caffeine · review moderation check · weekly digest, '
                                   'cron Monday 09:00 · 300 ms, pool of 25, 200 concurrent'),
            ('Repository', 'github.com/AkAyu44/library-portal, branch lab13 (second project: reactive-demo/)')],
)
doc.core_properties.author = 'Kuat Bektursyn'
doc.core_properties.last_modified_by = 'Kuat Bektursyn'
doc.core_properties.title = TITLE
k = Kit(doc, LAB)
REACTIVE = ROOT / 'reactive-demo' / 'src' / 'main' / 'java' / 'kz' / 'iitu' / 'reactive' / 'SlowReactiveController.java'

# ---------------------------------------------------------------- data from the real runs
tests_log = k.out('raw_tests.log')
total_tests = re.findall(r'Tests run: (\d+), Failures: 0, Errors: 0, Skipped: \d+$', tests_log, re.M)[-1]
lab13_tests = sum(int(n) for n in re.findall(
    r'Tests run: (\d+), Failures: 0, Errors: 0, Skipped: 0, Time elapsed: [\d.]+ s -- in kz\.iitu\.library\.Lab13\w+', tests_log))


def perf(key):
    data = json.loads(k.out(f'perf-{key}.json'))
    s, p = data['summary'], data['latencyPercentiles']
    return {'rps': s['requestsPerSec'], 'p50': p['p50'] * 1000, 'p99': p['p99'] * 1000, 'avg': s['average'],
            'errors': sum(data.get('errorDistribution', {}).values()), 'slowest': s['slowest']}


P = {key: perf(key) for key in ('mvc-platform', 'mvc-virtual', 'webflux-delay', 'webflux-blocking', 'webflux-fixed')}

# ---------------------------------------------------------------- 1. aim
k.h1('1. Aim and deviations from the handout')
k.para('The handout names three ways to raise a throughput ceiling: wait less with a cache, wait elsewhere with @Async and '
       '@Scheduled, and make waiting cheap with virtual threads or WebFlux. I applied each of them to the Library Portal '
       'with the individual variant 7, and then measured the difference with the load generator oha. Every number in the report '
       'was produced by a run I can repeat: docs/lab13/probe.sh for the cache, @Async and @Scheduled evidence, '
       'docs/lab13/perf.sh for the throughput runs.')
k.para('Variant 7 asks for ReviewService.forBook cached with Caffeine, a review moderation check as the @Async task, a weekly digest '
       '(cron, Monday 09:00) as the @Scheduled job, and for the load test a 300 ms delay, a Tomcat pool of 25 and 200 concurrent requests. '
       'The portal had no reviews yet, so I created them: a reviews table (migration V9), a Review entity, ReviewService, '
       'a ModerationService and a small REST API. The cache key is the book id.')
k.table(['Handout', 'What I did instead', 'Why'], [
    ['Java 21 LTS', 'Java 25 (the project JDK)', 'The portal has been on JDK 25 since lab 1; virtual threads and WebFlux behave the same'],
    ['Lab 12 tests must still pass', 'All of them pass: ' + total_tests + ' tests, none failing', 'The suite is part of every run (section 8)'],
    ['Lab 11 API chain permits /api/slow', 'A separate security chain, registered only in the profile perf', 'The handout says to remove the permission before the merge; this way it cannot reach the merged code'],
    ['A second project in reactive-demo/', 'reactive-demo/ inside the repository, port 8081', 'As the handout says, with only the reactive web starter, so Spring Boot starts Reactor Netty'],
    ['Docker for the Redis variants', 'Not needed: variant 7 uses Caffeine', 'No Redis container was started'],
], key='dev', caption='Where I deviated and why', widths=[4.2, 5.8, 6.5], font=9)

# ---------------------------------------------------------------- 2. task 1
k.h1('2. Task 1. Wait less: the cache')
k.para('Caching is switched on in its own configuration class, not on the application class. The cached method is '
       'ReviewService.forBook. It returns BookReviews, a record that implements Serializable and holds ReviewDto records, so the cache never '
       'sees a JPA entity and a hit cannot trigger a LazyInitializationException. Redis would also accept this value.')
k.code(k.strip_package(k.src('reviews/CacheConfig.java')).strip(), 'cacheconfig', 'CacheConfig: @EnableCaching in a class of its own')
service_text = k.src('reviews/ReviewService.java')
k.code(k.between(k.strip_package(service_text), '/** The visible reviews', 'public Review find', include_end=False).strip(),
       'service', 'ReviewService: one cached read and three write paths, each of them evicts')
k.para('There are four ways a book\'s reviews can change: a review is added, edited or deleted, and the moderation changes its status when it '
       'finishes. The first three carry @CacheEvict. The fourth is a write path as well, because a rejected review has to disappear from the cached '
       'list, so ModerationService evicts the entry itself when it saves its decision (section 3). Forgetting that one would have left a '
       'PENDING review in the cache for ten minutes.')
yml = k.res('application.yml')
k.code(k.between(yml, '  # Lab 13, task 1', '    # Lab 13, task 2', include_end=False).strip(),
       'cacheyml', 'application.yml: one named cache, at most 500 entries, ten minutes, statistics on (for the evidence)')
k.para('One limit of this design I met while running the tests. A cache-aside read has a small window: a reader that selected the old row just before the moderation committed can put the old value into the cache just '
       'after the moderation evicted it, and the stale entry then lives until it expires (ten minutes here). My first version of two tests polled the cached read while the moderation was committing and failed once in a '
       'full run for exactly this reason. In the application the window is a few milliseconds wide, and the ten-minute expiry bounds the damage. I changed the tests to wait on the database or on the eviction and not to read the cache '
       'in the meantime. If stale entries mattered more, the options are a shorter expiry, or storing a version number in the entry and refusing to replace a newer one with an older one.')
k.h2('2.1 The second read runs no SQL')
k.para('The handout proves the cache with SQL logging. I did that and also counted the statements: the application counts the SQL '
       'Hibernate sends during a request (the SqlRecorder of lab 8) and returns the number with the reviews. Reading the same book twice, '
       'then updating a review and reading twice again gives 1, 0, 1, 0 statements. The log excerpt below the numbers is the select '
       'that the first and the third read sent.')
cache_out = k.out('task1_cache.txt')
k.code(k.between(cache_out, 'read 1', '### the SQL lines', include_end=False).strip(), 'cacheproof',
       'GET /api/lab13/read/{bookId}: SQL statements per read, around an update (docs/lab13/out/task1_cache.txt)', size=8)
k.figure('01_task1_cache.png', 'The reviews workbench: the second read shows 0 SQL statements and the cache panel shows the key, the hit and the miss counters', max_h=17.0)
k.h2('2.2 The cache seen from outside')
k.para('From outside, the cache is visible in two places: /actuator/caches lists the cache and its type, and my own '
       '/api/lab13/cache shows what the Actuator does not: the keys, the hit and miss counts, and the type of the cached value, '
       'BookReviews (a DTO).')
k.code(k.out('task1_cache_outside.txt').strip(), 'outside', 'The cache from outside (docs/lab13/out/task1_cache_outside.txt)', size=8)
k.figure('06_actuator_caches.png', 'GET /actuator/caches as an administrator (the endpoint is exposed in application.yml and, as before, ADMIN only)')

# ---------------------------------------------------------------- 3. task 2
k.h1('3. Task 2. Wait elsewhere: @Async')
k.para('The moderation check takes two seconds, which I simulate with a sleep. ReviewService.add saves the review as PENDING and calls '
       'ModerationService.check with the id of the review, not the entity: the method runs on another thread, outside the transaction of '
       'the caller, so it loads a fresh Review in its own transaction. The pool behind @Async is sized in application.yml and its threads are named async-.')
mod_text = k.strip_package(k.src('reviews/ModerationService.java'))
k.code(k.between(mod_text, '/** Called through the Spring proxy', 'private ModerationResult moderate', include_end=False).strip(),
       'moderation', 'ModerationService: the @Async method and the self-invocation mistake next to it')
k.code(k.strip_package(k.src('reviews/AsyncConfig.java')).strip() + '\n\n' + k.between(yml, '  task:', '\nserver:', include_end=False).strip(),
       'asyncconf', 'AsyncConfig and the executor settings in application.yml')
k.h2('3.1 Before and after')
async_out = k.out('task2_async.txt')
k.code(k.between(async_out, 'self-invocation (the mistake)', 'responses:', include_end=False).strip(), 'timing',
       'curl -w "%{time_total}" on the endpoint that triggers the task', size=9)
k.para('Called through the proxy, the request returns HTTP 202 in about eight milliseconds. The two seconds happen on an async- thread. The log shows both '
       'thread names: the request thread http-nio-8080-exec-N receives the request and the async thread does the work.')
k.code(k.between(async_out, '### the application log', None).strip(), 'asynclog',
       'The application log: a request thread, an async- thread, and the request thread again for the self-invocation', size=7.5)
k.h2('3.2 Breaking it on purpose: self-invocation')
k.para('ModerationService.checkViaSelfInvocation calls this.check(id). The call goes to the object itself, not to the Spring proxy that wraps it, so '
       'the @Async advice never runs. The result is in the same listing above: HTTP 200 after 2.019 s, and the log line for that request says '
       '"on http-nio-8080-exec-4", the same thread that received it. The response body of the endpoint also states it (ranOn equals requestThread). '
       'The fix is to call the method from another bean, which is what ReviewService does.')
k.figure('02_task2_async.png', 'The workbench: the self-invocation answered after 2016 ms on the request thread; the pool after submitting 55 slow tasks', max_h=14.0)
k.h2('3.3 The pool: core 4, maximum 8, queue 50')
k.para('A ThreadPoolTaskExecutor starts a new thread for a task only while it has fewer than core-size threads. After that tasks go into the queue, and the pool '
       'grows towards max-size only when the queue is full. I submitted 55 tasks of three seconds at once with POST /api/lab13/flood. '
       'The state right after the submit: 5 threads running (4 core threads for the first four tasks, the 5th thread for the 55th task, which found the queue full), '
       '50 tasks waiting, none rejected. Sixty tasks would end with 8 threads, 50 queued and 2 rejected with a TaskRejectedException; a test proves that case too.')
k.code(k.out('task2_pool.txt').strip(), 'pool', 'The pool configuration and the state after 55 tasks (docs/lab13/out/task2_pool.txt)', size=7.5)

# ---------------------------------------------------------------- 4. task 3
k.h1('4. Task 3. Wait elsewhere: @Scheduled')
k.para('The variant asks for a weekly digest, Monday at 09:00. A cron expression without a zone follows the time zone of the server, so the same jar would '
       'fire at a different moment in another data centre. I stated the zone, Asia/Almaty, on the annotation. The cron and the zone are properties with the '
       'variant\'s values as defaults, which lets me show the job at work in ten seconds instead of waiting for Monday. The job only reads the database '
       '(it counts the reviews of the last seven days), and a cron trigger is the right kind here: the handout\'s advice on fixedDelay is for jobs that '
       'must not overlap themselves, and a job that runs once a week cannot overlap itself.')
dj = k.strip_package(k.src('reviews/DigestJob.java'))
k.code(k.between(dj, 'public static final String DEFAULT_CRON', 'private final ReviewRepository', include_end=False).strip() + '\n...\n'
       + k.between(dj, '@Scheduled(cron', '/** The body of the job', include_end=False).strip(),
       'digest', 'DigestJob: the trigger and its zone')
k.code(k.between(k.res('application.yml'), '    # Lab 13, task 3', '\nserver:', include_end=False).strip(), 'schedyml',
       'application.yml: the scheduler thread prefix')
k.code(k.out('task3_scheduled.txt').strip(), 'schedlog', 'The scheduler at work, started with --app.reviews.digest-cron="*/10 * * * * *" (docs/lab13/out/task3_scheduled.txt)', size=7)
k.para('The log shows one line every ten seconds, each on the thread sched-1, and the first lines count zero new reviews because I had not yet added any. '
       'GET /api/lab13/scheduler also shows that with the real cron, 0 0 9 * * MON, the next fire time is a Monday 09:00 in Asia/Almaty; a test asserts that.')
k.figure('03_task3_scheduler.png', 'The scheduler panel: trigger, zone, next fire time and the last run on a sched- thread')

# ---------------------------------------------------------------- 5. task 4
k.h1('5. Task 4. Make waiting cheap: virtual threads')
k.para('The endpoint /api/slow does nothing but wait 300 ms and echo the thread that served it. It exists only in the perf profile, together with its own '
       'security chain that permits it, so a normal start of the application neither has the endpoint nor opens it. The unit test Lab13ApiTests checks that outside the profile an anonymous '
       'call is answered with 401 and a signed-in one with 404 (docs/lab13/out/task4_slow_not_merged.txt).')
k.code(k.between(k.strip_package(k.src('perf/SlowController.java')), '@RestController', None).strip(), 'slow', 'SlowController: only in the perf profile')
k.code(k.between(k.strip_package(k.src('perf/PerfSecurity.java')), '@Configuration', None).strip(), 'perfsec', 'PerfSecurity: the explicit permission, in a chain that exists only in the perf profile')
k.code(k.res('application-perf.yml').strip(), 'perfyml', 'application-perf.yml: a deliberately small Tomcat pool; application-vt.yml adds spring.threads.virtual.enabled: true')
k.h2('5.1 The ceiling, computed before the run')
k.para('Little\'s law says that the number of requests in the system equals the arrival rate times the time each request stays. For a fixed pool this turns into a ceiling: '
       'throughput can not exceed threads divided by the time a request holds a thread. With 25 threads and 0.3 s that is 25 / 0.3 = 83.3 requests per second. '
       'I wrote that number in application-perf.yml before I started the server.')
k.h2('5.2 The measurement')
k.para('I ran the application as a jar (the devtools restart classloader is not in the packaged jar, so it cannot disturb a measurement), with the profile perf, '
       'made 500 requests at 50 concurrent as a warm-up and discarded them, and then ran exactly: oha -n 2000 -c 200 http://localhost:8080/api/slow. For the second '
       'run I added the profile vt, restarted, warmed up and measured again with the same command. oha 1.17.0, the official Windows release; the machine has a Core i5-11400H with 12 logical processors.')
k.table(['Configuration', 'Concurrency', 'req/s', 'p50, ms', 'p99, ms', 'Errors'], [
    ['MVC, platform threads (pool of 25)', 200, f"{P['mvc-platform']['rps']:.1f}", f"{P['mvc-platform']['p50']:.0f}", f"{P['mvc-platform']['p99']:.0f}", P['mvc-platform']['errors']],
    ['MVC, virtual threads', 200, f"{P['mvc-virtual']['rps']:.1f}", f"{P['mvc-virtual']['p50']:.0f}", f"{P['mvc-virtual']['p99']:.0f}", P['mvc-virtual']['errors']],
], key='vt', caption='Platform against virtual threads, same command (docs/lab13/out/perf-mvc-*.json)', widths=[6.0, 2.3, 2.0, 2.0, 2.0, 1.8], font=9)
k.para('The thread field of one response shows which kind served it: "Thread[#71,http-nio-8080-exec-19,5,main]" is a platform thread of the Tomcat pool, '
       '"VirtualThread[#2240,tomcat-handler-2173]/runnable@ForkJoinPool-1-worker-10" is a virtual thread. The first run reached 82.5 req/s, 99 % of the ceiling of 83.3. '
       'The other 175 of the 200 clients were queueing: 200 requests in flight divided by 82.5 req/s is 2.42 s, and the measured average latency was '
       f"{P['mvc-platform']['avg']:.2f} s. With virtual threads the pool is no longer the limit, because all 200 requests can wait at the same time. The ceiling becomes 200 / 0.3 = 667 req/s "
       f"and I measured {P['mvc-virtual']['rps']:.0f}, 89 % of it, with a p50 of {P['mvc-virtual']['p50']:.0f} ms, which is the sleep itself. The run lasts only 3.4 s, and the p99 of "
       f"{P['mvc-virtual']['p99']:.0f} ms shows that the first requests paid for creating threads and for the JIT. I kept the numbers as measured.")
k.para('With virtual threads, throughput is limited by what the requests do when they are not sleeping and by the concurrency the load generator offers. '
       'If /api/slow ran a query on PostgreSQL instead of sleeping, the limit would be the connection pool, 10 connections by default in Hikari, and then the database itself: '
       'thousands of virtual threads would simply wait for ten connections.')

# ---------------------------------------------------------------- 6. task 5
k.h1('6. Task 5. Make waiting cheap: a WebFlux endpoint')
k.para('Adding the WebFlux starter to the portal would change nothing, because with both web starters present Spring Boot configures Spring MVC. So reactive-demo/ is a separate minimal project '
       '(Spring Boot 4.1.1, only spring-boot-starter-webflux) on port 8081. Its three endpoints wait the same 300 ms in three ways.')
k.code(k.between(k.strip_package(REACTIVE.read_text(encoding='utf8')), '@GetMapping("/slow")', None).strip(), 'reactive',
       'SlowReactiveController: Mono.delay, the mistake, and the fix on boundedElastic', size=8)
k.para('The server is Reactor Netty: the thread names in the responses are reactor-http-nio-N, and there is no Tomcat on this classpath. I counted the event-loop threads by sending 120 requests '
       'to /blocking at once: they were answered by reactor-http-nio-1 to reactor-http-nio-12, ten each (docs/lab13/out/webflux_event_loop_threads.txt). Twelve is the number of logical processors, '
       'which is the Reactor Netty default.')
k.table(['Configuration', 'Concurrency', 'req/s', 'p50, ms', 'p99, ms', 'Errors'], [
    ['WebFlux, Mono.delay', 200, f"{P['webflux-delay']['rps']:.1f}", f"{P['webflux-delay']['p50']:.0f}", f"{P['webflux-delay']['p99']:.0f}", P['webflux-delay']['errors']],
    ['WebFlux, Thread.sleep on the event loop', 200, f"{P['webflux-blocking']['rps']:.1f}", f"{P['webflux-blocking']['p50']:.0f}", f"{P['webflux-blocking']['p99']:.0f}", P['webflux-blocking']['errors']],
    ['WebFlux, sleep on boundedElastic', 200, f"{P['webflux-fixed']['rps']:.1f}", f"{P['webflux-fixed']['p50']:.0f}", f"{P['webflux-fixed']['p99']:.0f}", P['webflux-fixed']['errors']],
], key='wf', caption='The three reactive endpoints, same command (docs/lab13/out/perf-webflux-*.json)', widths=[6.0, 2.3, 2.0, 2.0, 2.0, 1.8], font=9)
k.para(f"Mono.delay reached {P['webflux-delay']['rps']:.0f} req/s with the tightest tail of all runs (p99 {P['webflux-delay']['p99']:.0f} ms), because no thread waits: a timer fires after 300 ms. "
       f"The blocking endpoint collapsed to {P['webflux-blocking']['rps']:.1f} req/s. The twelve event-loop threads were each held for 300 ms, so Little's law predicts 12 / 0.3 = 40 req/s. "
       f"The tail is worse than the throughput suggests: p50 was {P['webflux-blocking']['p50'] / 1000:.1f} s and p99 {P['webflux-blocking']['p99'] / 1000:.1f} s, "
       f"the slowest request {P['webflux-blocking']['slowest']:.1f} s. Netty pins each connection to one loop, so every loop has about 17 connections behind it and a sleeping loop serves none of them. "
       "A pool shares its queue between its threads, an event loop does not.")
k.para(f"Moving the sleep to Schedulers.boundedElastic() recovered the throughput to {P['webflux-fixed']['rps']:.0f} req/s, but only part of what the reactive code can do. "
       "boundedElastic is a pool with a cap, 10 threads per CPU, 120 here, so its ceiling is 120 / 0.3 = 400 req/s and 200 requests in flight do not fit. "
       f"The p50 of {P['webflux-fixed']['p50']:.0f} ms is two delays: half the requests waited one full 300 ms for a free thread before they started their own. I reached 83 % of that cap.")
k.figure('07_throughput.png', 'Measured throughput against the Little\'s law ceiling of each configuration')

# ---------------------------------------------------------------- 7. task 6
k.h1('7. Task 6. Evidence and commit')
k.para('docs/lab13-evidence.md holds the results table, the computed ceiling, the explanation of the numbers and what surprised me; evidence.py generates it from the JSON '
       'that oha wrote, so the table cannot drift away from the runs. The table below is the same one.')
rows = [
    ['MVC, platform threads (pool of 25)', 200, 'mvc-platform'],
    ['MVC, virtual threads', 200, 'mvc-virtual'],
    ['WebFlux, Mono.delay', 200, 'webflux-delay'],
    ['WebFlux, Thread.sleep on the event loop', 200, 'webflux-blocking'],
    ['WebFlux, sleep on boundedElastic', 200, 'webflux-fixed'],
]
k.table(['Configuration', 'Concurrency', 'req/s', 'p50, ms', 'p99, ms', 'Errors'],
        [[label, c, f"{P[key]['rps']:.1f}", f"{P[key]['p50']:.0f}", f"{P[key]['p99']:.0f}", P[key]['errors']] for label, c, key in rows],
        key='all', caption='The evidence table of task 6', widths=[6.0, 2.3, 2.0, 2.0, 2.0, 1.8], font=9)
ceil = {'mvc-platform': 25, 'mvc-virtual': 200, 'webflux-delay': 200, 'webflux-blocking': 12, 'webflux-fixed': 120}
k.table(['Configuration', 'Threads that can wait', 'Ceiling, req/s', 'Measured', 'Share'],
        [[label, ceil[key], f"{ceil[key] / 0.3:.0f}", f"{P[key]['rps']:.1f}", f"{P[key]['rps'] / (ceil[key] / 0.3) * 100:.0f} %"] for label, _, key in rows],
        key='ceil', caption='Ceilings by Little\'s law against the measurements', widths=[6.0, 3.2, 2.6, 2.4, 2.0], font=9)
k.para('Two numbers surprised me, and the evidence file says so. Blocking WebFlux hit its ceiling to the digit (39.7 of 40), but with a 24.7 s p99 that the average does not show. '
       'Virtual threads stopped at 89 % of their ceiling in a 3.4 s run.')

# ---------------------------------------------------------------- 8. tests
k.h1('8. Tests')
k.para(f'The lab 13 classes hold {lab13_tests} cases and the whole suite ran with {total_tests} tests, none failing (docs/lab13/out/raw_tests.log). '
       'Each class checks one task with the real beans, the real database and the real filter chain. The table lists them with their display names.')
names = {}
for cls, task in [('Lab13CacheTests', 'Task 1'), ('Lab13AsyncTests', 'Task 2'), ('Lab13ExecutorTests', 'Task 2, defence question 3'),
                  ('Lab13SchedulingTests', 'Task 3'), ('Lab13ApiTests', 'API, task 4')]:
    text = k.test(f'{cls}.java')
    names[cls] = (task, re.findall(r'@DisplayName\("([^"]+)"\)', text))
rows_t = []
for cls, (task, display) in names.items():
    for name in display:
        rows_t.append([task, cls.replace('Lab13', '').replace('Tests', ''), name])
k.table(['Task', 'Class', 'What the test asserts'], rows_t, key='tests', caption='Lab 13 test cases', widths=[2.6, 2.4, 11.5], font=8)

# ---------------------------------------------------------------- 9. defence
k.h1('9. Answers to the defence questions')
k.qa('Q', [
    ('Your cache is Caffeine and we deploy two instances. A librarian corrects a title on instance A. What does instance B return, for how long, and what would you change?',
     'Instance B keeps its own Caffeine map, so it returns the old value until its entry expires or is evicted by a write that B itself handles. With expireAfterWrite=10m that is at most ten minutes. '
     'To change it I would use a shared store, Redis, so both instances see one entry and one eviction. A shorter expiry on the reviews cache would also cut the window, at the price of more selects.'),
    ('Why does the async method take the loan\'s identifier rather than the Loan entity?',
     'The async method runs on another thread, after the caller\'s transaction and persistence context are gone. An entity passed in would be detached, its lazy fields would fail, '
     'and the two threads would share a mutable object. With the id the method loads fresh state in a transaction of its own. In this project ModerationService.check(long reviewId) does exactly that.'),
    ('Your executor has queue-capacity: 50 and max-size: 8. Fifty-five slow tasks arrive at once. How many threads run, how many tasks wait, and what happens to the rest?',
     'The pool starts a thread per task only up to core-size 4, queues the next 50, and starts a fifth thread for the 55th because the queue is full. Five threads run, 50 wait, none is rejected, and the live '
     'POST /api/lab13/flood returned poolSizeNow 5, queuedNow 50, rejected 0. At 60 tasks the pool grows to 8 threads, 50 wait and the last 2 are rejected with a TaskRejectedException (Lab13ExecutorTests).'),
    ('What did you compute as the ceiling for the platform-thread run? Why was the measurement below it, or, if it was above, what did you get wrong?',
     'I computed 25 / 0.3 s = 83.3 req/s. I measured 82.5, so 99 % of it. The small difference is the cost of the requests that are not sleeping and of the clients\' connections; it is below the ceiling because the ceiling '
     'assumes every thread is busy every instant.'),
    ('With virtual threads enabled, what limits throughput now? What would limit it if /api/slow queried PostgreSQL instead of sleeping?',
     'The 200 concurrent requests the load generator keeps in flight (200 / 0.3 = 667 req/s). With a query it would be the Hikari pool, 10 connections by default, and then PostgreSQL: virtual threads make waiting for a connection cheap, '
     'they do not make the connection pool larger.'),
    ('Explain the collapse of /blocking in numbers: how many event-loop threads did your machine have, and what throughput does that predict?',
     'Twelve, one for each logical processor; I counted reactor-http-nio-1 to -12. Each is held 300 ms per request, so 12 / 0.3 = 40 req/s. I measured 39.7.'),
    ('boundedElastic recovered only part of the throughput. Why not all of it?',
     'It is still a pool. Its cap is 10 threads per CPU, 120 here, so its ceiling is 400 req/s and 200 concurrent requests do not all fit; some wait for a thread, which is why p50 doubled to 599 ms. '
     'I measured 331 req/s, 83 % of the cap, because creating threads and handing work to another pool also costs time.'),
    ('Would you move the catalogue to WebFlux? Give one argument for and two against, specific to this project.',
     'For: if the catalogue had to call many slow external services at once, the event loop would hold thousands of waiting calls on a few threads. Against: the portal reads and writes through JPA and JDBC, which block, so every '
     'repository call would have to be moved to boundedElastic and the main benefit disappears; and the whole stack around it, Thymeleaf pages, MVC controllers and the Spring Security chain of labs 10 and 11, is written for blocking code, '
     'so the move is a rewrite of the application and not a change of one controller.'),
])

# ---------------------------------------------------------------- 10. conclusion
CONCLUSION = [
    'For the catalogue I would choose virtual threads, with the cache in front of the reads that are asked for repeatedly. The portal uses JPA, Flyway, Thymeleaf and a blocking security chain, '
    'and virtual threads let that code keep its shape: the measurement went from 82.5 to 595 requests per second by adding one property, and nothing else changed. WebFlux reached 647 under the same '
    'load, only 9 % more, but it asks for a different programming model, and the blocking run showed what one forgotten Thread.sleep costs there: 40 requests per second and a 25 second tail.',
    'The three tools solve different problems. The cache removes work, so it helps only when the same read repeats, and it needs an eviction on every write path; I found a fourth path, the moderation result, '
    'only by writing the test. @Async and @Scheduled move work away from the request, and @Async silently stops working when the call comes from the same class. Virtual threads and WebFlux do not remove the wait, they make '
    'it cheap, and Little\'s law told me before each run what number to expect: all five measurements were between 83 % and 99 % of it.',
]
words = sum(len(p.split()) for p in CONCLUSION)
assert 150 <= words <= 260, words
k.h1('10. Conclusion')
for text in CONCLUSION:
    k.para(text)

# ---------------------------------------------------------------- 11. rubric
k.h1('11. Where each rubric criterion is covered')
k.table(['Criterion', 'Points', 'Where'], [
    ['Cache configured, DTO cached, every write path evicts', '12', 'Section 2: CacheConfig, BookReviews record, add/edit/delete/moderation evict, listing 2 to 4, tests'],
    ['@Async with a sized, named executor; context passed by identifier', '8', 'Section 3: pool 4/8/50, prefix async-, check(long reviewId), self-invocation shown'],
    ['@Scheduled with the right trigger and an explicit zone for cron', '5', 'Section 4: cron 0 0 9 * * MON, zone Asia/Almaty, thread sched-'],
    ['Platform versus virtual threads measured under identical conditions', '10', 'Section 5: same command, warm-up, concurrency 200, p50 and p99, ceiling computed first'],
    ['WebFlux project with the non-blocking, blocking and fixed endpoints measured', '10', 'Section 6: reactive-demo/, three endpoints, thread counts'],
    ['Evidence file: complete table, computed ceiling, explanation', '5', 'Section 7 and docs/lab13-evidence.md'],
], key='rubric', caption='Assessment of the work (50 points) and the sections that answer it', widths=[7.0, 1.6, 7.9], font=9)
k.para('The deductions of the handout, and why none applies: every throughput figure has its concurrency next to it; the report uses p50 and p99, not averages (the average is quoted only to check Little\'s law); '
       'the cache holds a DTO, not an entity; /api/slow exists only in the perf profile, so it is not permitted in the merged code; every number can be reproduced with perf.sh.')

target = LAB / 'RWPSF_Lab13_IT1-2409IS_Bektursyn.docx'
doc.save(target)
print(target, 'figures:', len(k.FIG), 'tables:', len(k.TAB), 'listings:', len(k.LST), 'conclusion words:', words)
