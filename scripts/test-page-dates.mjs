import assert from 'node:assert/strict';
import { execFileSync, spawnSync } from 'node:child_process';
import { mkdirSync, mkdtempSync, readFileSync, renameSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { after, test } from 'node:test';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { createPageHistory } from '../.vitepress/config/page-history.mts';

const restoreScript = fileURLToPath(new URL('restore-git-history.mjs', import.meta.url));
const temp = mkdtempSync(path.join(tmpdir(), 'page-dates-'));
after(() => rmSync(temp, { recursive: true, force: true }));

const oldPage = 'docs/src/old.md';
const bundledPage = 'docs/src/bundled.md';
const newPage = 'docs/src/new.md';

function git(cwd, args, date) {
  return execFileSync('git', ['-c', 'user.name=Test', '-c', 'user.email=test@example.invalid', '-c', 'commit.gpgsign=false', ...args], {
    cwd,
    encoding: 'utf8',
    stdio: ['ignore', 'pipe', 'pipe'],
    // The author date is always earlier, so a reader of the wrong field is caught.
    env: { ...process.env, ...(date && { GIT_COMMITTER_DATE: date, GIT_AUTHOR_DATE: '2020-01-01T00:00:00Z' }) },
  }).trim();
}

const origin = path.join(temp, 'origin');
mkdirSync(path.join(origin, 'docs/src'), { recursive: true });
git(temp, ['init', '-q', origin]);
function commit(date, files) {
  for (const [file, content] of Object.entries(files)) writeFileSync(path.join(origin, file), content);
  git(origin, ['add', '-A']);
  git(origin, ['commit', '-qm', `Change ${Object.keys(files).join(', ')}`], date);
}
commit('2026-01-02T03:04:05Z', {
  [oldPage]: 'old\n',
  [bundledPage]: '<!-- @include: ../../.framework-bundle/errors.en.inc -->\n',
});
commit('2026-02-03T04:05:06Z', { [newPage]: 'new\n' });
commit('2026-03-04T05:06:07Z', { 'other.txt': 'other\n' });

let count = 0;
function clone(...options) {
  const dir = path.join(temp, `clone-${count += 1}`);
  // A file:// URL, because --depth is ignored for a plain local path.
  git(temp, ['clone', '-q', ...options, pathToFileURL(origin).href, dir]);
  return dir;
}

function restore(cwd, env = {}) {
  const clean = { ...process.env };
  delete clean.GITHUB_ACTIONS;
  return spawnSync(process.execPath, [restoreScript], { cwd, encoding: 'utf8', env: { ...clean, ...env } });
}

const isShallow = (dir) => git(dir, ['rev-parse', '--is-shallow-repository']);
const times = async (dir) => {
  const history = createPageHistory(dir);
  return Promise.all([oldPage, newPage].map(async (file) => (await history.pageCommit(file))?.time));
};
const expected = [Date.parse('2026-01-02T03:04:05Z'), Date.parse('2026-02-03T04:05:06Z')];

test('the build restores the history before it reads any date', () => {
  const { scripts } = JSON.parse(readFileSync(new URL('../package.json', import.meta.url), 'utf8'));
  assert.match(scripts.build, /^node scripts\/restore-git-history\.mjs && .*vitepress\.js build/);
});

test('a shallow clone is completed and each page gets its own commit date', async () => {
  const dir = clone('--depth=1');
  assert.equal(isShallow(dir), 'true');
  assert.deepEqual(await times(dir), [undefined, undefined]);

  const result = restore(dir);
  assert.equal(result.status, 0, result.stderr);
  assert.equal(isShallow(dir), 'false');
  assert.deepEqual(await times(dir), expected);
});

test('when the history cannot be completed the build goes on and no page has a date', async () => {
  const dir = clone('--depth=1');
  git(dir, ['remote', 'set-url', 'origin', pathToFileURL(path.join(temp, 'user:secret@missing')).href]);
  const result = restore(dir);
  assert.equal(result.status, 0);
  assert.match(result.stderr, /could not complete the history/);
  assert.doesNotMatch(result.stdout + result.stderr, /secret/);
  assert.equal(isShallow(dir), 'true');
  assert.deepEqual(await times(dir), [undefined, undefined]);
  assert.deepEqual(await createPageHistory(dir).allPageCommits('docs'), []);
});

test('a complete clone and a GitHub Actions checkout are left as they are', async () => {
  const full = clone();
  git(full, ['remote', 'set-url', 'origin', pathToFileURL(path.join(temp, 'missing')).href]);
  const result = restore(full);
  assert.deepEqual([result.status, result.stdout, result.stderr], [0, '', '']);
  assert.deepEqual(await times(full), expected);

  const actions = clone('--depth=1');
  assert.equal(restore(actions, { GITHUB_ACTIONS: 'true' }).status, 0);
  assert.equal(isShallow(actions), 'true');
});

test('untracked pages and pages filled from the framework JAR have no date', async () => {
  const dir = clone();
  writeFileSync(path.join(dir, 'docs/src/injected.md'), 'injected\n');
  const history = createPageHistory(dir);
  assert.equal(await history.pageCommit('docs/src/injected.md'), undefined);
  assert.equal(await history.pageCommit(bundledPage), undefined);
  assert.deepEqual((await history.allPageCommits('docs')).map(({ file }) => file), [newPage, oldPage]);
});

test('a tracked page that is missing from the working tree is skipped', async () => {
  const dir = clone();
  renameSync(path.join(dir, oldPage), path.join(dir, 'docs/src/renamed.md'));
  const history = createPageHistory(dir);
  assert.equal(await history.pageCommit('docs/src/renamed.md'), undefined);
  assert.deepEqual((await history.allPageCommits('docs')).map(({ file }) => file), [newPage]);
});

test('history keeps three newest changes per page and dates use the newest one', async () => {
  const dir = clone();
  for (const subject of ['one', 'two', 'three']) {
    writeFileSync(path.join(dir, oldPage), subject);
    git(dir, ['commit', '-qam', subject]);
  }
  const history = createPageHistory(dir);
  const recent = (await history.allPageCommits('docs')).filter(row => row.file === oldPage);
  assert.deepEqual(recent.map(row => row.commit.subject), ['three', 'two', 'one']);
  assert.deepEqual(await history.pageCommit(oldPage), recent[0].commit);
});
