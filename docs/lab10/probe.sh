#!/bin/bash
# Lab 10: every refusal of the report, produced by real HTTP requests to the running application.
# Run from Git Bash while the application is up:  bash docs/lab10/probe.sh
# Output goes to docs/lab10/out/*.txt; nothing is typed into the report by hand.
set -u
BASE=http://localhost:8080
OUT=$(cd "$(dirname "$0")" && pwd)/out
JAR=$(mktemp -d)
PSQL=/c/Users/kuatw/tools/pgsql/bin/psql
export PGPASSWORD=springlab
sql() { "$PSQL" -h localhost -U springlab -d springlab -c "$1"; }
heads() { grep -iE '^(HTTP|Location|Set-Cookie)' | tr -d '\r'; }

# the token is read from a page with a POST form, exactly as a browser would get it
token_from() { curl -s -b "$1" -c "$1" "$BASE$2" | grep -o 'name="_csrf"[^>]*value="[^"]*' | head -1 | sed 's/.*value="//'; }
token_api() { curl -s -b "$1" -c "$1" "$BASE/api/lab10/me" | sed 's/.*"token":"\([^"]*\)".*/\1/'; }

login() {   # login <cookie-jar> <user> <password> [remember]
    local t; t=$(token_from "$1" /login)
    curl -s -i -b "$1" -c "$1" -X POST "$BASE/login" --data-urlencode "username=$2" \
        --data-urlencode "password=$3" --data-urlencode "_csrf=$t" ${4:+--data-urlencode "remember-me=on"}
}

book() {    # a valid BookForm, so only security can refuse it
    echo "title=$1&author=Csrf+Demo&genre=NOVEL&year=2020&publishedOn=2020-01-01&available=true"
}

code() { curl -s -o /dev/null -w '%{http_code} %{redirect_url}' "$@"; }

# ------------------------------------------------------------------ task 3.4: the access matrix
matrix_column() {   # matrix_column <name> <cookie-jar>
    local jar=$2 t
    t=$(token_api "$jar")       # a valid token for every column, so CSRF never decides the matrix
    printf '%-22s %s\n' "GET /"                "$(code -b "$jar" "$BASE/")"
    printf '%-22s %s\n' "GET /books"           "$(code -b "$jar" "$BASE/books")"
    printf '%-22s %s\n' "POST /books (create)" "$(code -b "$jar" -X POST "$BASE/books" -d "$(book "Matrix+$1+$RANDOM")&_csrf=$t")"
    printf '%-22s %s\n' "GET /admin"           "$(code -b "$jar" "$BASE/admin")"
    printf '%-22s %s\n' "GET /nowhere"         "$(code -b "$jar" "$BASE/nowhere")"
}

{
    echo "### anonymous"; matrix_column anonymous "$JAR/anon"
    login "$JAR/user" user user123 > /dev/null;   echo "### user";  matrix_column user "$JAR/user"
    login "$JAR/admin" admin admin123 > /dev/null; echo "### admin"; matrix_column admin "$JAR/admin"
    echo "### API without a session (entry point for /api/**)"
    curl -s -i "$BASE/api/books" | heads
    t=$(token_api "$JAR/user")
    echo "### user: DELETE /api/books/999999 with the token (URL rule: /api/books/** non-GET -> ADMIN)"
    curl -s -i -b "$JAR/user" -X DELETE -H "X-CSRF-TOKEN: $t" "$BASE/api/books/999999" | heads
    echo "### user: POST /api/lab10/method-security (URL rule passes, @PreAuthorize refuses)"
    curl -s -b "$JAR/user" -X POST -H "X-CSRF-TOKEN: $t" "$BASE/api/lab10/method-security"; echo
    ta=$(token_api "$JAR/admin")
    echo "### admin: the same call"
    curl -s -b "$JAR/admin" -X POST -H "X-CSRF-TOKEN: $ta" "$BASE/api/lab10/method-security"; echo
} > "$OUT/matrix.txt" 2>&1

# ------------------------------------------------------------------ task 4: CSRF, the three calls of listing 8
{
    echo "### 1. log in and keep the session cookie"
    login "$JAR/c" admin admin123 | heads
    echo "### 2. a POST with the session but WITHOUT the token"
    curl -s -i -b "$JAR/c" -X POST "$BASE/books" -d "$(book Forged)" | heads
    t=$(token_from "$JAR/c" /books/new)
    echo "### 3. the same request with the token taken from the page (_csrf=${t:0:8}...)"
    curl -s -i -b "$JAR/c" -X POST "$BASE/books" -d "$(book Genuine+$RANDOM)&_csrf=$t" | heads
    other=$(token_from "$JAR/other" /login)
    echo "### 4. a token of ANOTHER session (_csrf=${other:0:8}...) with this session cookie"
    curl -s -i -b "$JAR/c" -X POST "$BASE/books" -d "$(book Stolen)&_csrf=$other" | heads
    echo "### the hidden field in the HTML of /books/new, loaded twice"
    for i in 1 2; do
        curl -s -b "$JAR/c" "$BASE/books/new" | grep -o '<input type="hidden" name="_csrf"[^>]*>' \
            | sed 's/value="\(.\{8\}\)[^"]*"/value="\1..."/' | uniq -c
    done
} > "$OUT/csrf.txt" 2>&1

# ------------------------------------------------------------------ task 2.4: hashes and enabled = false
{
    sql "select username, password_hash, length(password_hash) as len, enabled from app_user order by id;"
    sql "select u.username, r.role from user_role r join app_user u on u.id = r.user_id order by u.id, r.role;"
    echo "### reader disabled: update app_user set enabled = false where username = 'reader'"
    sql "update app_user set enabled = false where username = 'reader';"
    login "$JAR/r" reader user123 | heads
    curl -s -b "$JAR/r" "$BASE/login?error" | grep -o '<p class="alert"[^<]*' | sed 's/<p[^>]*>//'
    sql "update app_user set enabled = true where username = 'reader';"
    echo "### wrong password for an existing user"
    login "$JAR/w1" user wrong | heads
    curl -s -b "$JAR/w1" "$BASE/login?error" | grep -o '<p class="alert"[^<]*' | sed 's/<p[^>]*>//'
    echo "### an unknown user — the same answer"
    login "$JAR/w2" nobody user123 | heads
    curl -s -b "$JAR/w2" "$BASE/login?error" | grep -o '<p class="alert"[^<]*' | sed 's/<p[^>]*>//'
} > "$OUT/users.txt" 2>&1

# ------------------------------------------------------------------ variant 7: remember-me
{
    echo "### 1. log in with remember-me=on"
    login "$JAR/rm" user user123 remember | heads
    sql "select username, left(series, 8) as series, left(token, 8) as token, last_used from persistent_logins;"
    echo "### 2. only the remember-me cookie, no JSESSIONID (the browser was restarted)"
    grep remember-me "$JAR/rm" | awk -F'\t' '{print "localhost\tFALSE\t/\tFALSE\t0\tremember-me\t" $7}' > "$JAR/rm-only"
    curl -s -i -b "$JAR/rm-only" -c "$JAR/rm-only" "$BASE/books" | heads
    curl -s -b "$JAR/rm-only" -c "$JAR/rm-only" "$BASE/api/lab10/me" | sed 's/,"csrf".*/}/'; echo
    sql "select username, left(series, 8) as series, left(token, 8) as token, last_used from persistent_logins;"
    echo "### 3. logout deletes the row and the cookie"
    t=$(token_api "$JAR/rm-only")
    curl -s -i -b "$JAR/rm-only" -c "$JAR/rm-only" -X POST "$BASE/logout" -d "_csrf=$t" | heads
    sql "select count(*) as remembered_browsers from persistent_logins;"
} > "$OUT/remember_me.txt" 2>&1

rm -rf "$JAR"
echo "written: $OUT/{matrix,csrf,users,remember_me}.txt"
