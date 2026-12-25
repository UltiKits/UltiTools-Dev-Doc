#!/usr/bin/env bash
set -euo pipefail

script=$(cd -- "$(dirname -- "$0")" && pwd)/fetch-central-metadata.sh
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/bin"
export CENTRAL_FIXTURE="$work"
export CENTRAL_FETCH_ATTEMPTS=4 CENTRAL_FETCH_DELAY=3

cat > "$work/bin/curl" <<'SH'
#!/bin/bash
while [ "$1" != '-o' ]; do shift; done
body=$2
read -r status < "$CENTRAL_FIXTURE/statuses"
sed -i '1d' "$CENTRAL_FIXTURE/statuses"
if [ "$status" = 200 ]; then
  printf '<metadata/>\n' > "$body"
  printf '200'
else
  printf '%s' "$status"
  exit 22
fi
SH
cat > "$work/bin/sleep" <<'SH'
#!/bin/bash
printf '%s\n' "$1" >> "$CENTRAL_FIXTURE/sleeps"
SH
chmod +x "$work/bin/curl" "$work/bin/sleep"
export PATH="$work/bin:$PATH"

printf '429\n429\n429\n200\n' > "$work/statuses"
bash "$script" > "$work/output" 2> "$work/error"
diff -u <(printf '<metadata/>\n') "$work/output"
diff -u <(printf '3\n6\n12\n') "$work/sleeps"
echo 'PASS 429 retries use exponential backoff and can recover'

printf '429\n429\n429\n429\n' > "$work/statuses"
: > "$work/sleeps"
if bash "$script" > "$work/output" 2> "$work/error"; then exit 1; fi
test ! -s "$work/output"
diff -u <(printf '3\n6\n12\n') "$work/sleeps"
grep -Fq 'Maven Central rate-limited every attempt' "$work/error"
echo 'PASS exhaustion consisting only of 429 responses has its own diagnosis'

printf '500\n429\n503\n429\n' > "$work/statuses"
if bash "$script" > "$work/output" 2> "$work/error"; then exit 1; fi
test ! -s "$work/output"
grep -Fq 'no response' "$work/error"
if grep -Fq 'Maven Central rate-limited every attempt' "$work/error"; then exit 1; fi
echo 'PASS mixed HTTP failures keep the general diagnosis'

unset CENTRAL_FETCH_ATTEMPTS
printf '503\n503\n503\n503\n503\n200\n' > "$work/statuses"
: > "$work/sleeps"
bash "$script" > "$work/output" 2> "$work/error"
diff -u <(printf '<metadata/>\n') "$work/output"
grep -Fq 'attempt 5/6 failed' "$work/error"
diff -u <(printf '3\n6\n9\n12\n15\n') "$work/sleeps"
echo 'PASS the default allows six attempts'
