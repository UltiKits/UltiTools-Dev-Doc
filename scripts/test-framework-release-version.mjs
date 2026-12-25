import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdtempSync, mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';

const script = fileURLToPath(new URL('./framework-release-version.sh', import.meta.url));

function read(t, config) {
  const cwd = mkdtempSync(path.join(tmpdir(), 'release-version-'));
  t.after(() => rmSync(cwd, { recursive: true, force: true }));
  mkdirSync(path.join(cwd, '.vitepress'));
  if (config !== null) writeFileSync(path.join(cwd, '.vitepress/config.mts'), config);
  return spawnSync('bash', [script], { cwd, encoding: 'utf8' });
}

test('prints the current release version without the v prefix', (t) => {
  const result = read(t, "versionsConfig: {\n    current: 'v7.10.0',\n}\n");
  assert.equal(result.status, 0, result.stderr);
  assert.equal(result.stdout, '7.10.0\n');
});

for (const [name, config] of [
  ['no config file', null],
  ['no current key', 'versionsConfig: {}\n'],
  ['two current keys', "  current: 'v1.0.0',\n  current: 'v2.0.0',\n"],
]) {
  test(`fails instead of printing an empty key with ${name}`, (t) => {
    const result = read(t, config);
    assert.notEqual(result.status, 0);
    assert.equal(result.stdout, '');
    assert.match(result.stderr, /framework-release-version:/);
  });
}
