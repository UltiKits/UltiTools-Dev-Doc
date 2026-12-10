#!/usr/bin/env bash
set -euo pipefail

fail() {
  echo "check-alpha-merge: $*" >&2
  exit 1
}

[[ ${ALPHA_EXPECTED_COMMIT:-} =~ ^[0-9a-f]{40}$ ]] || fail 'ALPHA_EXPECTED_COMMIT must be the event merge SHA'
if [ "${1:-}" = --injected ]; then
  node -e '
    const { readFileSync } = require("node:fs");
    const status = JSON.parse(readFileSync(".vitepress/dist/snapshot-status.json", "utf8"));
    if (status.commit !== process.env.ALPHA_EXPECTED_COMMIT) {
      console.error("check-alpha-merge: injected commit does not match the event merge commit:", status.commit);
      process.exitCode = 1;
    }
  '
  exit
fi

[[ ${ALPHA_REF:-} =~ ^refs/pull/[0-9]+/merge$ ]] || fail 'ALPHA_REF must name a PR merge ref'
[[ ${PR_HEAD_SHA:-} =~ ^[0-9a-f]{40}$ ]] || fail 'PR_HEAD_SHA must be the event PR head SHA'
git fetch --no-tags --depth=2 origin "$ALPHA_REF" || \
  fail "$ALPHA_REF merge ref is unavailable; resolve PR conflicts or rerun with a current merge ref"
actual=$(git rev-parse FETCH_HEAD)
[ "$actual" = "$ALPHA_EXPECTED_COMMIT" ] || fail "merge ref changed since this workflow was triggered (expected $ALPHA_EXPECTED_COMMIT, got $actual)"
second_parent=$(git rev-parse --verify 'FETCH_HEAD^2' 2>/dev/null) || second_parent=''
[ "$second_parent" = "$PR_HEAD_SHA" ] || fail "$actual does not contain the event PR head as its second parent"
echo "check-alpha-merge: $ALPHA_REF resolves to $actual with PR head $PR_HEAD_SHA"
