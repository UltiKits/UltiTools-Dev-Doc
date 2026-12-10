#!/usr/bin/env bash
set -euo pipefail

script=$(cd -- "$(dirname -- "$0")" && pwd)/check-alpha-merge.sh
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
git init -q --bare "$work/remote"
git init -q "$work/tools"
cd "$work/tools"
git remote add origin "file://$work/remote"
export GIT_AUTHOR_NAME=Fixture GIT_AUTHOR_EMAIL=fixture@example.test
export GIT_COMMITTER_NAME=$GIT_AUTHOR_NAME GIT_COMMITTER_EMAIL=$GIT_AUTHOR_EMAIL
tree=$(git mktree </dev/null)
base=$(git commit-tree "$tree" -m base)
head=$(git commit-tree "$tree" -p "$base" -m head)
other=$(git commit-tree "$tree" -p "$base" -m other)
merge=$(git commit-tree "$tree" -p "$base" -p "$head" -m merge)
export ALPHA_REF=refs/pull/42/merge
export ALPHA_EXPECTED_COMMIT=$merge PR_HEAD_SHA=$head
git push -q origin "$merge:$ALPHA_REF"

bash "$script"
echo 'PASS PR merge ref has the event merge and head commits'

if PR_HEAD_SHA=$other bash "$script" > "$work/output" 2>&1; then exit 1; fi
grep -Fq 'does not contain the event PR head as its second parent' "$work/output"
echo 'PASS merge commit with a different PR head is rejected'

if ALPHA_EXPECTED_COMMIT=$other bash "$script" > "$work/output" 2>&1; then exit 1; fi
grep -Fq 'merge ref changed since this workflow was triggered' "$work/output"
echo 'PASS moving merge ref is rejected'

if ALPHA_REF=refs/pull/43/merge bash "$script" > "$work/output" 2>&1; then exit 1; fi
grep -Fq 'merge ref is unavailable; resolve PR conflicts or rerun with a current merge ref' "$work/output"
echo 'PASS missing merge ref fails instead of falling back to the head'

mkdir -p .vitepress/dist
printf '{"commit":"%s"}\n' "$merge" > .vitepress/dist/snapshot-status.json
bash "$script" --injected
printf '{"commit":"%s"}\n' "$head" > .vitepress/dist/snapshot-status.json
if bash "$script" --injected > "$work/output" 2>&1; then exit 1; fi
grep -Fq 'injected commit does not match the event merge commit' "$work/output"
echo 'PASS master toolchain output must identify the validated merge commit'
