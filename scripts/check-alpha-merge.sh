#!/usr/bin/env bash
set -euo pipefail

fail() {
  echo "check-alpha-merge: $*" >&2
  exit 1
}

[[ ${ALPHA_COMMIT:-} =~ ^[0-9a-f]{40}$ ]] || fail 'ALPHA_COMMIT must be the event merge SHA'
if [ "${1:-}" = --injected ]; then
  node -e '
    const { readFileSync } = require("node:fs");
    const status = JSON.parse(readFileSync(".vitepress/dist/snapshot-status.json", "utf8"));
    if (status.commit !== process.env.ALPHA_COMMIT) {
      console.error("check-alpha-merge: injected commit does not match the event merge commit:", status.commit);
      process.exitCode = 1;
    }
  '
  exit
fi

[[ ${PR_HEAD_SHA:-} =~ ^[0-9a-f]{40}$ ]] || fail 'PR_HEAD_SHA must be the event PR head SHA'
git fetch --no-tags --depth=2 origin "$ALPHA_COMMIT" || \
  fail "event merge commit $ALPHA_COMMIT is unavailable; resolve any PR conflicts and trigger a new run if GitHub no longer serves this commit"
actual=$(git rev-parse FETCH_HEAD)
[ "$actual" = "$ALPHA_COMMIT" ] || fail "fetched $actual instead of event merge commit $ALPHA_COMMIT"
second_parent=$(git rev-parse --verify 'FETCH_HEAD^2' 2>/dev/null) || \
  fail "$actual is not a merge commit; resolve any PR conflicts and trigger a new run"
[ "$second_parent" = "$PR_HEAD_SHA" ] || fail "$actual does not contain the event PR head as its second parent"
echo "check-alpha-merge: verified event merge commit $actual with PR head $PR_HEAD_SHA"
