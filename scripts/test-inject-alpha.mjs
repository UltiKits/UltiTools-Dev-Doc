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

for (const [name, stdout, message] of [
  ['missing merge ref', '', /merge ref .* unavailable; resolve PR conflicts/],
  ['moved merge ref', `${sha}\t${ref}\n`, /resolved .* but expected .*; rerun/],
]) {
  test(`refuses ${name} before downloading the candidate`, (t) => {
    const bin = mkdtempSync(path.join(tmpdir(), 'inject-alpha-'));
    t.after(() => rmSync(bin, { recursive: true, force: true }));
    writeFileSync(path.join(bin, 'git'), `#!/bin/sh\nprintf %s '${stdout}'\n`, { mode: 0o755 });
    const result = spawnSync(process.execPath, [script], {
      env: { ...process.env, PATH: bin, ALPHA_REF: ref, ALPHA_EXPECTED_COMMIT: 'b'.repeat(40) }, encoding: 'utf8',
    });
    assert.equal(result.status, 1, result.stderr);
    assert.match(result.stderr, message);
    assert.doesNotMatch(result.stderr, /curl/);
  });
}
