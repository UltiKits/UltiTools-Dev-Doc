import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';

const script = fileURLToPath(new URL('./inject-alpha.mjs', import.meta.url));
const ref = 'refs/pull/42/merge';
const sha = 'a'.repeat(40);

test('downloads the event merge SHA even when the live merge ref has moved', (t) => {
  const bin = mkdtempSync(path.join(tmpdir(), 'inject-alpha-'));
  t.after(() => rmSync(bin, { recursive: true, force: true }));
  const eventSha = 'b'.repeat(40);
  writeFileSync(path.join(bin, 'git'), `#!/bin/sh
if [ "$3" = '${ref}' ]; then
  printf 'live merge ref was queried\\n' >&2
  printf '${sha}\\t${ref}\\n'
else
  printf '${sha}\\trefs/heads/main\\n'
fi
`, { mode: 0o755 });
  writeFileSync(path.join(bin, 'curl'), `#!/bin/sh
for url do :; done
case "$url" in
  */pom.xml) printf '<project><version>999.0.0-SNAPSHOT</version></project>' ;;
  *) printf 'download requested: %s\\n' "$url" >&2; exit 22 ;;
esac
`, { mode: 0o755 });
  const result = spawnSync(process.execPath, [script], {
    env: { ...process.env, PATH: bin, ALPHA_REPO: 'example/docs', ALPHA_REF: ref, ALPHA_COMMIT: eventSha },
    encoding: 'utf8',
  });
  assert.equal(result.status, 1, result.stderr);
  assert.ok(result.stderr.includes(`download requested: https://codeload.github.com/example/docs/tar.gz/${eventSha}`), result.stderr);
  assert.doesNotMatch(result.stderr, /live merge ref was queried/);
  assert.match(result.stderr, /event merge commit .* unavailable/);
});

test('refuses a missing merge ref when no commit was supplied', (t) => {
  const bin = mkdtempSync(path.join(tmpdir(), 'inject-alpha-'));
  t.after(() => rmSync(bin, { recursive: true, force: true }));
  writeFileSync(path.join(bin, 'git'), '#!/bin/sh\nexit 0\n', { mode: 0o755 });
  const result = spawnSync(process.execPath, [script], {
    env: { ...process.env, PATH: bin, ALPHA_REF: ref, ALPHA_COMMIT: '' }, encoding: 'utf8',
  });
  assert.equal(result.status, 1, result.stderr);
  assert.match(result.stderr, /merge ref .* unavailable; resolve any PR conflicts/);
  assert.doesNotMatch(result.stderr, /curl/);
});

test('refuses a malformed pinned commit before contacting Git or codeload', () => {
  const result = spawnSync(process.execPath, [script], {
    env: { ...process.env, PATH: '', ALPHA_COMMIT: 'alpha' }, encoding: 'utf8',
  });
  assert.equal(result.status, 1, result.stderr);
  assert.match(result.stderr, /^inject-alpha: ALPHA_COMMIT must be a 40-hex-char SHA\s*$/);
});
