#!/bin/bash
# Lab 13: the HTTP and log evidence of the report, produced by real requests to the running application.
# Start the application first, with the digest every ten seconds so the scheduler can be seen at work:
#   java -jar target/library-portal-1.0.0.jar --app.reviews.digest-cron="*/10 * * * * *" > docs/lab13/out/app.log
# Then, from Git Bash:  bash docs/lab13/probe.sh        Output goes to docs/lab13/out/*.txt; nothing is typed by hand.
set -u
BASE=http://localhost:8080
OUT=$(cd "$(dirname "$0")" && pwd)/out
LOG="$OUT/app.log"
JAR=$(mktemp)
mkdir -p "$OUT"

login() {          # login <user> <password> <cookie-jar> -> prints the CSRF token of the session
    local jar=$3 token
    token=$(curl -s -b "$jar" -c "$jar" "$BASE/login" | grep -o 'name="_csrf"[^>]*value="[^"]*' | head -1 | sed 's/.*value="//')
    curl -s -o /dev/null -b "$jar" -c "$jar" -X POST "$BASE/login" --data-urlencode "username=$1" \
        --data-urlencode "password=$2" --data-urlencode "_csrf=$token"
    curl -s -b "$jar" -c "$jar" "$BASE/api/lab10/me" | sed 's/.*"token":"\([^"]*\)".*/\1/'
}
X=$(login user user123 "$JAR")
AJAR=$(mktemp)
AX=$(login admin admin123 "$AJAR")

get()  { curl -s -b "$JAR" "$BASE$1"; }
post() { curl -s -b "$JAR" -X POST -H "X-CSRF-TOKEN: $X" -H 'Content-Type: application/json' "$BASE$1" ${2:+-d "$2"}; }
put()  { curl -s -b "$JAR" -X PUT -H "X-CSRF-TOKEN: $X" -H 'Content-Type: application/json' "$BASE$1" -d "$2"; }
del()  { curl -s -o /dev/null -w '%{http_code}' -b "$JAR" -X DELETE -H "X-CSRF-TOKEN: $X" "$BASE$1"; }
timed() {          # timed <label> <curl args...> -> the status and the total time, as the handout asks (curl -w)
    echo "$1: $(curl -s -o /dev/null -w 'HTTP %{http_code} in %{time_total}s' "${@:2}")"
}
lines_since() { tail -n +"$(($1 + 1))" "$LOG"; }

BOOK=$(get '/api/books?size=1' | sed 's/.*"content":\[{"id":\([0-9]*\).*/\1/')
get "/api/reviews?bookId=$BOOK" > /dev/null

{
    echo "### task 1: the same read twice (book $BOOK). SQL statements are counted by the application"
    # clear the entry first by writing a review, then read three times around an update
    CREATED=$(post /api/reviews "{\"bookId\":$BOOK,\"reviewer\":\"Aigerim\",\"rating\":5,\"text\":\"Clear and useful\"}")
    ID=$(echo "$CREATED" | sed 's/.*"id":\([0-9]*\).*/\1/')
    echo "POST /api/reviews -> $CREATED"
    sleep 3                                              # the moderation takes 2 s
    START=$(wc -l < "$LOG")
    echo; echo "read 1 (after the write, the entry was evicted):"; get "/api/lab13/read/$BOOK"
    echo; echo "read 2 (same request again):";                     get "/api/lab13/read/$BOOK"
    echo; echo "PUT /api/reviews/$ID (an update evicts):"
    put "/api/reviews/$ID" '{"text":"Clear, useful and short","rating":4}'
    sleep 3
    echo; echo "read 3 (after the update):";                       get "/api/lab13/read/$BOOK"
    echo; echo "read 4 (again):";                                  get "/api/lab13/read/$BOOK"
    echo
    echo "### the SQL lines the application logged between the first read and the last (select ... from reviews)"
    lines_since "$START" | grep -E "from$|^ *r1_0|from reviews|reviews r1_0" | head -20
    echo "(select statements on the reviews table in that window: $(lines_since "$START" | grep -c 'from reviews r1_0\|from$' ))"
} > "$OUT/task1_cache.txt" 2>&1

{
    echo "### the cache seen from outside"
    echo "GET /api/lab13/cache (hits and misses counted by Caffeine, the key is the book id):"
    get /api/lab13/cache
    echo; echo
    echo "GET /actuator/caches (as admin, Actuator endpoint exposed in application.yml):"
    curl -s -b "$AJAR" "$BASE/actuator/caches"
    echo
} > "$OUT/task1_cache_outside.txt" 2>&1

{
    echo "### task 2: the moderation check takes 2 seconds (stands in for a call to a moderation service)"
    START=$(wc -l < "$LOG")
    timed "self-invocation (the mistake)  " -b "$JAR" -X POST -H "X-CSRF-TOKEN: $X" "$BASE/api/reviews/$ID/moderate?mode=self"
    timed "@Async through the proxy       " -b "$JAR" -X POST -H "X-CSRF-TOKEN: $X" "$BASE/api/reviews/$ID/moderate?mode=async"
    echo
    echo "responses:"
    post "/api/reviews/$ID/moderate?mode=self"; echo
    post "/api/reviews/$ID/moderate?mode=async"; echo
    sleep 3
    echo; echo "### the application log: the request thread (http-nio-...) and the async- thread"
    lines_since "$START" | grep -E "moderating review|after [0-9]+ ms on" | sed 's/^[0-9T:.+-]* *//' | cut -c1-170
} > "$OUT/task2_async.txt" 2>&1

{
    echo "### task 2: the pool (core 4, max 8, queue 50); 55 tasks of 3 seconds submitted at once"
    echo "configuration:"; get /api/lab13/executor; echo
    echo; echo "POST /api/lab13/flood?tasks=55&seconds=3 -> the state right after the submit:"
    post "/api/lab13/flood?tasks=55&seconds=3"; echo
    sleep 25
    echo; echo "after the burst has drained:"; get /api/lab13/executor; echo
} > "$OUT/task2_pool.txt" 2>&1

{
    echo "### task 3: the weekly digest, started with --app.reviews.digest-cron=\"*/10 * * * * *\" to be visible"
    echo "GET /api/lab13/scheduler:"; get /api/lab13/scheduler; echo
    echo; echo "### the application log: one line every ten seconds on a sched- thread"
    grep "weekly digest" "$LOG" | sed 's/^\([0-9T:.]*\)+05:00 *INFO [0-9]* --- \[[^]]*\] \[ *\([^]]*\)\].*: /\1  [\2]  /' | tail -6
} > "$OUT/task3_scheduled.txt" 2>&1

{
    echo "### task 4 (merged code): /api/slow does not exist outside the perf profile"
    timed "anonymous GET /api/slow     " "$BASE/api/slow"
    timed "signed-in GET /api/slow     " -b "$JAR" "$BASE/api/slow"
} > "$OUT/task4_slow_not_merged.txt" 2>&1

del "/api/reviews/$ID" > /dev/null
rm -f "$JAR" "$AJAR"
echo "probe finished: $(ls "$OUT"/task*.txt | wc -l) files"
