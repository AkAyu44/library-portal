#!/bin/bash
# Lab 13, tasks 4 and 5: the numbers of the evidence table, produced by real runs of oha against real servers.
# Prerequisites: PostgreSQL is running; ./mvnw -DskipTests package (main) and reactive-demo/mvnw -DskipTests package.
# Run from Git Bash:  bash docs/lab13/perf.sh        -> docs/lab13/out/perf-*.json and perf-*.log
# Every configuration: a warm-up (500 requests, 50 concurrent, discarded), then the measured run
# (2000 requests, 200 concurrent) with exactly the same command.
# The script starts its own servers and stops only those (by the PID it got from the shell). If something
# already listens on 8080 or 8081 it refuses to run instead of killing it.
set -u
ROOT=$(cd "$(dirname "$0")/../.." && pwd)
OUT="$ROOT/docs/lab13/out"
OHA=/c/Users/kuatw/tools/oha/oha-windows-amd64.exe
MAIN_JAR="$ROOT/target/library-portal-1.0.0.jar"
REACT_JAR="$ROOT/reactive-demo/target/reactive-demo-1.0.0.jar"
WARM_N=500; WARM_C=50; N=2000; C=200
mkdir -p "$OUT"
SERVER_PID=""

port_free() {      # port_free <port>: succeeds when nothing answers there
    ! curl -s -o /dev/null --max-time 2 "http://localhost:$1/"
}
start_server() {   # start_server <log> <java args...>: remembers the PID of the process it started
    local log=$1; shift
    java -jar "$@" > "$log" 2>&1 &
    SERVER_PID=$!
}
stop_server() {
    if [ -n "$SERVER_PID" ]; then kill "$SERVER_PID" 2>/dev/null; wait "$SERVER_PID" 2>/dev/null; fi
    SERVER_PID=""
    sleep 3
}
wait_up() {        # wait until the URL answers with anything
    local tries=0
    until curl -s -o /dev/null "$1"; do
        sleep 1; tries=$((tries + 1))
        [ $tries -gt 90 ] && { echo "server did not start: $1"; return 1; }
    done
    return 0       # the status of an until loop is that of its last body command, which is the failed test above
}
measure() {        # measure <name> <url>
    "$OHA" -n $WARM_N -c $WARM_C --no-tui "$2" > /dev/null 2>&1
    "$OHA" -n $N -c $C --no-tui --output-format json "$2" > "$OUT/perf-$1.json"
    curl -s "$2" > "$OUT/perf-$1.sample.json"
    echo "$1 done"
}

port_free 8080 || { echo "port 8080 is in use: stop that application first"; exit 1; }
port_free 8081 || { echo "port 8081 is in use: stop that application first"; exit 1; }
trap stop_server EXIT

# --- MVC, platform threads (Tomcat pool of 25) -------------------------------------------------
start_server "$OUT/perf-mvc-platform.log" "$MAIN_JAR" --spring.profiles.active=perf
wait_up http://localhost:8080/api/slow && measure mvc-platform http://localhost:8080/api/slow
stop_server

# --- MVC, virtual threads (the same profile plus spring.threads.virtual.enabled) ---------------
start_server "$OUT/perf-mvc-virtual.log" "$MAIN_JAR" --spring.profiles.active=perf,vt
wait_up http://localhost:8080/api/slow && measure mvc-virtual http://localhost:8080/api/slow
stop_server

# --- WebFlux: Mono.delay, Thread.sleep on the event loop, Thread.sleep on boundedElastic --------
start_server "$OUT/perf-webflux.log" "$REACT_JAR"
wait_up http://localhost:8081/slow && {
    measure webflux-delay http://localhost:8081/slow
    measure webflux-blocking http://localhost:8081/blocking
    measure webflux-fixed http://localhost:8081/fixed
}
stop_server
echo finished
