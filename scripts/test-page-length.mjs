import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';

const script = fileURLToPath(new URL('./check-page-length.mjs', import.meta.url));

/** Runs the check on a temporary tree. pages: path under the source directory -> text. */
function check(t, pages) {
  const source = mkdtempSync(path.join(tmpdir(), 'page-length-'));
  t.after(() => rmSync(source, { recursive: true, force: true }));
  for (const [name, text] of Object.entries(pages)) {
    const file = path.join(source, name);
    mkdirSync(path.dirname(file), { recursive: true });
    writeFileSync(file, text);
  }
  const { status, stdout } = spawnSync(process.execPath, [script, source], { encoding: 'utf8' });
  return { status, stdout, warnings: stdout.split('\n').filter((line) => line.startsWith('::warning')) };
}

test('a page over its limit gets a warning and the exit code stays 0', (t) => {
  const { status, stdout, warnings } = check(t, {
    'guide/essentials/long.md': 'a'.repeat(20_001),
    'zh/guide/essentials/long.md': '字'.repeat(12_001),
  });
  assert.equal(status, 0);
  assert.equal(warnings.length, 2);
  assert.match(warnings[0], /file=.*guide\/essentials\/long\.md,.*has 20,001 characters, over the limit of 20,000/);
  assert.match(warnings[1], /file=.*zh\/guide\/essentials\/long\.md,.*has 12,001 characters, over the limit of 12,000/);
  assert.match(stdout, /2 pages checked, 2 over the limit/);
});

test('pages at their limit get no warning', (t) => {
  const { status, stdout, warnings } = check(t, {
    'guide/page.md': 'a'.repeat(20_000),
    'zh/guide/page.md': '字'.repeat(12_000),
  });
  assert.equal(status, 0);
  assert.deepEqual(warnings, []);
  assert.match(stdout, /2 pages checked, 0 over the limit/);
});

test('line endings and characters outside the basic plane do not inflate the count', (t) => {
  const { warnings } = check(t, {
    'guide/page.md': 'a\r\n'.repeat(10_000),
    'zh/guide/page.md': '🧪'.repeat(12_000),
  });
  assert.deepEqual(warnings, []);
});

test('release notes and pages outside the guide are left out', (t) => {
  const { status, stdout, warnings } = check(t, {
    'guide/release-notes/7.0.0.md': 'a'.repeat(30_000),
    'zh/guide/release-notes/7.0.0.md': '字'.repeat(30_000),
    'index.md': 'a'.repeat(30_000),
    'guide/page.md': 'a',
  });
  assert.equal(status, 0);
  assert.deepEqual(warnings, []);
  assert.match(stdout, /1 pages checked, 0 over the limit/);
});

test('a missing directory is reported instead of looking like a pass', (t) => {
  const { status, warnings } = check(t, { 'guide/page.md': 'a' });
  assert.equal(status, 0);
  assert.equal(warnings.length, 1);
  assert.match(warnings[0], /Page length not checked.*zh\/guide/);
});
