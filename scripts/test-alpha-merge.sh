#!/usr/bin/env bash
set -euo pipefail

script=$(cd -- "$(dirname -- "$0")" && pwd)/check-alpha-merge.sh
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
git init -q --bare "$work/remote"
git -C "$work/remote" config uploadpack.allowAnySHA1InWant true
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
merge_ref=refs/pull/42/merge
export ALPHA_COMMIT=$merge PR_HEAD_SHA=$head
git push -q origin "$merge:$merge_ref"

bash "$script"
echo 'PASS event merge commit contains the PR head'

if PR_HEAD_SHA=$other bash "$script" > "$work/output" 2>&1; then exit 1; fi
grep -Fq 'does not contain the event PR head as its second parent' "$work/output"
echo 'PASS merge commit with a different PR head is rejected'

if ALPHA_COMMIT=$head bash "$script" > "$work/output" 2>&1; then exit 1; fi
grep -Fq 'is not a merge commit; resolve any PR conflicts' "$work/output"
echo 'PASS a non-merge commit is rejected'

new_merge=$(git commit-tree "$tree" -p "$other" -p "$head" -m moved-merge)
git push -q origin "+$new_merge:$merge_ref"
test "$(git ls-remote origin "$merge_ref" | cut -f1)" = "$new_merge"
bash "$script"
test "$(git rev-parse FETCH_HEAD)" = "$merge"
echo 'PASS event merge remains valid after alpha moves'

missing=$(printf '%040d' 1)
if ALPHA_COMMIT=$missing bash "$script" > "$work/output" 2>&1; then exit 1; fi
grep -Fq "event merge commit $missing is unavailable; resolve any PR conflicts" "$work/output"
echo 'PASS missing event commit fails instead of falling back to the live ref'

mkdir -p .vitepress/dist
printf '{"commit":"%s"}\n' "$merge" > .vitepress/dist/snapshot-status.json
bash "$script" --injected
printf '{"commit":"%s"}\n' "$head" > .vitepress/dist/snapshot-status.json
if bash "$script" --injected > "$work/output" 2>&1; then exit 1; fi
grep -Fq 'injected commit does not match the event merge commit' "$work/output"
echo 'PASS master toolchain output must identify the validated merge commit'
