#!/bin/bash
# Lab 11: the HTTP evidence of the report, produced by real requests to the running application.
# Run from Git Bash while the application is up:  bash docs/lab11/probe.sh
# Output goes to docs/lab11/out/*.txt; nothing is typed into the report by hand.
set -u
BASE=http://localhost:8080
OUT=$(cd "$(dirname "$0")" && pwd)/out
JAR=$(mktemp)
mkdir -p "$OUT"

csrf_page() { curl -s -b "$JAR" -c "$JAR" "$BASE/login" | grep -o 'name="_csrf"[^>]*value="[^"]*' | head -1 | sed 's/.*value="//'; }
T=$(csrf_page)
curl -s -o /dev/null -b "$JAR" -c "$JAR" -X POST "$BASE/login" --data-urlencode "username=user" \
    --data-urlencode "password=user123" --data-urlencode "_csrf=$T"
X=$(curl -s -b "$JAR" -c "$JAR" "$BASE/api/lab10/me" | sed 's/.*"token":"\([^"]*\)".*/\1/')

mint() {   # mint <person> <defect> -> the token text
    curl -s -b "$JAR" -X POST -H "X-CSRF-TOKEN: $X" "$BASE/api/lab11/mint?person=$1&defect=$2" \
        | sed 's/.*"token":"\([^"]*\)".*/\1/'
}
call() {   # call <invoice> <token-or-empty> <managed>
    if [ -n "$2" ]; then
        curl -s -i -H "Authorization: Bearer $2" -H "X-Device-Managed: $3" "$BASE/api/lab11/invoices/$1"
    else
        curl -s -i "$BASE/api/lab11/invoices/$1"
    fi | tr -d '\r' | grep -E '^(HTTP|WWW-Authenticate)|"decision"' | sed 's/"checks".*//' | cut -c1-200
}

{
    echo '### discovery document'
    curl -s "$BASE/.well-known/openid-configuration"; echo
    echo; echo '### JWKS (public key only)'
    curl -s "$BASE/oauth2/jwks"; echo
} > "$OUT/discovery.txt"

{
    echo '### the handout sample'
    curl -s "$BASE/api/lab11/sample"; echo
    echo; echo '### a minted valid token (header and payload decoded here with base64)'
    V=$(mint alex VALID); echo "$V"
    echo "$V" | cut -d. -f1 | tr '_-' '/+' | base64 -d 2>/dev/null; echo
    echo "$V" | cut -d. -f2 | tr '_-' '/+' | base64 -d 2>/dev/null; echo
} > "$OUT/tokens.txt"

{
    V=$(mint alex VALID)
    printf '%-34s' 'no token';                     call INV-1001 '' true | tr '\n' ' '; echo
    printf '%-34s' 'valid, INV-1001, managed';     call INV-1001 "$V" true | tr '\n' ' '; echo
    printf '%-34s' 'valid, INV-1004, unmanaged';   call INV-1004 "$V" false | tr '\n' ' '; echo
    printf '%-34s' 'valid, INV-1003 confidential'; call INV-1003 "$V" true | tr '\n' ' '; echo
    for d in EXPIRED TAMPERED ID_TOKEN ALG_NONE ALG_HS256 NO_SCOPE WRONG_ISSUER WRONG_AUDIENCE FOREIGN_KEY; do
        printf '%-34s' "$d"; call INV-1001 "$(mint alex $d)" true | tr '\n' ' '; echo
    done
    printf '%-34s' 'sally (sales) on INV-1001';    call INV-1001 "$(mint sally VALID)" true | tr '\n' ' '; echo
} > "$OUT/invoice_api.txt"

{
    echo '### token endpoint: unknown code, no CSRF token, no session'
    curl -s -i -X POST "$BASE/oauth2/token" -d grant_type=authorization_code -d code=nope -d client_id=workbench \
        | tr -d '\r' | grep -E '^(HTTP|Cache-Control)|error'
    echo; echo '### authorization request without PKCE (browser page, signed in)'
    curl -s -b "$JAR" "$BASE/oauth2/authorize?response_type=code&client_id=workbench&redirect_uri=http://localhost:8080/tokens/callback&scope=openid&state=s" \
        | grep -o '<code>[^<]*</code> — <span>[^<]*' | sed 's/<[^>]*>//g'
    echo; echo '### anonymous visitor on /oauth2/authorize'
    curl -s -o /dev/null -w '%{http_code} %{redirect_url}\n' "$BASE/oauth2/authorize?response_type=code"
} > "$OUT/oauth.txt"

curl -s -b "$JAR" "$BASE/api/lab11/audit" > "$OUT/audit.json"
curl -s "$BASE/api/lab11/negative-tests" -b "$JAR" > "$OUT/negative.json"
curl -s "$BASE/api/lab11/checklist" > "$OUT/checklist.json"
J2=$(mktemp)
X2=$(curl -s -c "$J2" "$BASE/api/lab10/me" | sed 's/.*"token":"\([^"]*\)".*/\1/')
S=$(curl -s "$BASE/api/lab11/sample" | sed 's/.*"token":"\([^"]*\)".*/\1/')
curl -s -b "$J2" -X POST -H "X-CSRF-TOKEN: $X2" -H 'Content-Type: application/json' -d "{\"token\":\"$S\"}" "$BASE/api/lab11/inspect" > "$OUT/sample_inspect.json"
rm -f "$J2"
rm -f "$JAR"
echo "written to $OUT"
