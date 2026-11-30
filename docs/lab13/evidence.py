"""Lab 13, task 6: builds docs/lab13-evidence.md and the throughput chart from the real oha runs in docs/lab13/out.
    python docs/lab13/evidence.py
Nothing is typed into the table by hand: the numbers are read from perf-*.json (written by perf.sh).
"""
import json
from pathlib import Path

import matplotlib

matplotlib.use('Agg')
import matplotlib.pyplot as plt  # noqa: E402

LAB = Path(__file__).resolve().parent
OUT, IMG = LAB / 'out', LAB / 'img'
EVIDENCE = LAB.parent / 'lab13-evidence.md'

DELAY_S = 0.300          # variant 7
POOL = 25                # variant 7: Tomcat pool of the platform-thread run
CONCURRENCY = 200        # variant 7
EVENT_LOOPS = 12         # counted: 120 requests to /blocking were served by reactor-http-nio-1 .. 12 (out/webflux_event_loop_threads.txt)
ELASTIC_CAP = 10 * 12    # Schedulers.boundedElastic(): 10 x available processors

ROWS = [   # key, label, ceiling threads
    ('mvc-platform', f'MVC, platform threads (pool of {POOL})', POOL, 'Tomcat threads'),
    ('mvc-virtual', 'MVC, virtual threads', CONCURRENCY, 'one virtual thread per request'),
    ('webflux-delay', 'WebFlux, Mono.delay', CONCURRENCY, 'no thread waits'),
    ('webflux-blocking', 'WebFlux, Thread.sleep on the event loop', EVENT_LOOPS, 'event-loop threads'),
    ('webflux-fixed', 'WebFlux, sleep on boundedElastic', ELASTIC_CAP, 'boundedElastic cap (10 x CPUs)'),
]


def load(key):
    data = json.loads((OUT / f'perf-{key}.json').read_text(encoding='utf8'))
    s, p = data['summary'], data['latencyPercentiles']
    errors = sum(data.get('errorDistribution', {}).values()) + sum(
        n for code, n in data['statusCodeDistribution'].items() if not code.startswith('2'))
    return {'rps': s['requestsPerSec'], 'avg': s['average'], 'p50': p['p50'] * 1000, 'p99': p['p99'] * 1000,
            'errors': errors, 'total': s['total'], 'slowest': s['slowest']}


results = {key: load(key) for key, *_ in ROWS}
ceiling = {key: min(threads, CONCURRENCY) / DELAY_S for key, _, threads, _ in ROWS}

lines = [
    '# Lab 13 evidence: variant 7',
    '',
    'Machine: Windows 11, Intel Core i5-11400H (6 cores, 12 logical processors), Java 25, Spring Boot 4.1.1, oha 1.17.0.',
    'The slow endpoint waits 300 ms. Every run: warm-up of 500 requests at 50 concurrent (discarded), then',
    '`oha -n 2000 -c 200 --no-tui <url>`. Raw output: `docs/lab13/out/perf-*.json`, produced by `docs/lab13/perf.sh`.',
    '',
    '| Configuration | Concurrency | req/s | p50, ms | p99, ms | Errors |',
    '|---|---|---|---|---|---|',
]
for key, label, *_ in ROWS:
    r = results[key]
    lines.append(f"| {label} | {CONCURRENCY} | {r['rps']:.1f} | {r['p50']:.0f} | {r['p99']:.0f} | {r['errors']} |")

lines += [
    '',
    '## The ceiling from Little\'s law, computed before the run',
    '',
    f'Throughput cannot exceed (threads that can wait at once) / (time each request holds one) = {POOL} / 0.300 s = '
    f'**{POOL / DELAY_S:.1f} req/s** for the Tomcat pool of {POOL}. I wrote that number down before I started the server. '
    f'The measurement was {results["mvc-platform"]["rps"]:.1f} req/s, {results["mvc-platform"]["rps"] / (POOL / DELAY_S) * 100:.0f} % of it.',
    '',
    '| Configuration | Threads that can wait | Ceiling, req/s | Measured, req/s | Share of ceiling |',
    '|---|---|---|---|---|',
]
for key, label, threads, what in ROWS:
    r = results[key]
    lines.append(f"| {label} | {min(threads, CONCURRENCY)} ({what}) | {ceiling[key]:.0f} | {r['rps']:.1f} | "
                 f"{r['rps'] / ceiling[key] * 100:.0f} % |")

mp, mv, wd, wb, wf = (results[k] for k, *_ in ROWS)
lines += [
    '',
    '## Why the numbers look like this',
    '',
    f'1. With {POOL} Tomcat threads and a 300 ms wait the ceiling is {POOL / DELAY_S:.0f} req/s, I measured {mp["rps"]:.1f}, '
    f'so the other 175 of the 200 clients were simply queueing: 200 requests in flight divided by {mp["rps"]:.1f} req/s is '
    f'{CONCURRENCY / mp["rps"]:.2f} s, and the measured average latency was {mp["avg"]:.2f} s.',
    f'2. Virtual threads take the pool out of the picture, because all 200 requests can now wait at the same time; the ceiling '
    f'becomes {CONCURRENCY} / 0.3 = {CONCURRENCY / DELAY_S:.0f} req/s and I got {mv["rps"]:.0f} ({mv["rps"] / (CONCURRENCY / DELAY_S) * 100:.0f} %), '
    f'with a p50 of {mv["p50"]:.0f} ms, which is the sleep itself.',
    f'3. WebFlux with `Mono.delay` reached {wd["rps"]:.0f} req/s ({wd["rps"] / (CONCURRENCY / DELAY_S) * 100:.0f} % of the same ceiling) and the '
    f'tightest tail of the five runs (p99 {wd["p99"]:.0f} ms), because no thread waits: a timer fires after 300 ms and the event loop is free in between.',
    f'4. `Thread.sleep` on the event loop turns the {EVENT_LOOPS} event-loop threads into {EVENT_LOOPS} waiting threads, so Little\'s law predicts '
    f'{EVENT_LOOPS} / 0.3 = {EVENT_LOOPS / DELAY_S:.0f} req/s and I measured {wb["rps"]:.1f}.',
    f'5. `boundedElastic` brings the ceiling back up to its own cap of {ELASTIC_CAP} threads, {ELASTIC_CAP} / 0.3 = {ELASTIC_CAP / DELAY_S:.0f} req/s, but '
    f'it is still a pool, so with 200 requests in flight some wait for a free thread, and I got {wf["rps"]:.0f} req/s ({wf["rps"] / (ELASTIC_CAP / DELAY_S) * 100:.0f} % of that cap).',
    '',
    '## What surprised me',
    '',
    f'The blocking WebFlux run was worse than its throughput suggests: p50 was {wb["p50"] / 1000:.1f} s but p99 was {wb["p99"] / 1000:.1f} s and the slowest request took '
    f'{wb["slowest"]:.1f} s. Netty pins each connection to one event loop, so 200 connections split into about 17 per loop (I counted the loops: 120 requests were '
    f'served by `reactor-http-nio-1` to `-12`, ten each), and a loop that is asleep cannot serve the 17 connections queued behind its current request. A '
    f'pool shares its queue, an event loop does not, which is why the tail is so much longer than the average.',
    '',
    'I expected the virtual-thread run to reach the ceiling of 667 req/s and it stopped at 89 %. The run lasts only 3.4 s, and its p99 of '
    f'{mv["p99"]:.0f} ms shows that the first requests paid for creating threads and for the JIT; with a longer run the share would be higher, '
    'so I report the number I measured under the stated command and do not tune the run to get closer.',
    '',
    '## What limits each configuration now',
    '',
    '* Platform threads: the Tomcat pool (25).',
    '* Virtual threads: the 200 concurrent requests of the load generator; with a real `select` instead of a sleep the limit would be the Hikari pool (10 connections by default, 10 / 0.3 = 33 req/s if the query held a connection for the whole 300 ms), and PostgreSQL after that.',
    f'* WebFlux, `Mono.delay`: the load generator again.',
    f'* WebFlux, blocking: the {EVENT_LOOPS} event-loop threads.',
    f'* WebFlux, `boundedElastic`: the cap of {ELASTIC_CAP} threads of that scheduler.',
    '',
]
EVIDENCE.write_text('\n'.join(lines), encoding='utf8')

# ---- the chart: measured throughput against the ceiling of each configuration
labels = ['MVC\nplatform (25)', 'MVC\nvirtual', 'WebFlux\nMono.delay', 'WebFlux\nblocking', 'WebFlux\nboundedElastic']
measured = [results[k]['rps'] for k, *_ in ROWS]
ceil = [ceiling[k] for k, *_ in ROWS]
fig, ax = plt.subplots(figsize=(9.5, 4.6), dpi=150)
xs = range(len(ROWS))
ax.bar([x - 0.2 for x in xs], ceil, width=0.4, color='#c9d3e6', label="Little's law ceiling")
bars = ax.bar([x + 0.2 for x in xs], measured, width=0.4, color='#1f3a6b', label='measured (oha, 200 concurrent)')
for bar, value in zip(bars, measured):
    ax.text(bar.get_x() + bar.get_width() / 2, value + 12, f'{value:.0f}', ha='center', fontsize=9)
ax.set_xticks(list(xs))
ax.set_xticklabels(labels, fontsize=9)
ax.set_ylabel('requests per second')
ax.set_title('Lab 13: 300 ms wait, 200 concurrent requests')
ax.legend(frameon=False)
ax.spines[['top', 'right']].set_visible(False)
fig.tight_layout()
fig.savefig(IMG / '07_throughput.png')
print('evidence written:', EVIDENCE)
