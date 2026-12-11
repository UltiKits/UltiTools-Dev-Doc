import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';

test('snapshot verification accepts the current deployed routes and sidebar shape', (t) => {
  const dir = mkdtempSync(path.join(tmpdir(), 'verify-snapshot-'));
  t.after(() => rmSync(dir, { recursive: true, force: true }));
  const snapshot = 'v7.7.0-SNAPSHOT';
  const en = '<script src="/assets/metadata.fixture.js"></script><meta name="robots" content="noindex">'
    + '<aside data-ut-version-state="alpha">This page describes the alpha branch and may change at any time</aside>';
  const zh = '<aside data-ut-version-state="alpha">本页内容来自 alpha 分支，随时可能变更，不属于任何已发布版本</aside>';
  const sidebar = { locales: { [snapshot]: { themeConfig: { sidebar: { [`${snapshot}/guide`]: [
    { link: `/${snapshot}/guide/advanced/module-dependencies` },
    { link: `/${snapshot}/guide/advanced/ulti-tools-plugin` },
  ] } } } } };
  const pages = {
    [`/${snapshot}/guide/introduction`]: en,
    [`/zh/${snapshot}/guide/introduction`]: zh,
    [`/${snapshot}/`]: en,
    [`/zh/${snapshot}/`]: zh,
    '/snapshot-status.json': JSON.stringify({ commit: 'a'.repeat(40), version: snapshot }),
    '/assets/metadata.fixture.js': `__VP_SITE_DATA__ = JSON.parse(${JSON.stringify(JSON.stringify(sidebar))})`,
    '/sitemap.xml': '<urlset/>',
    '/v6.5.0/guide/introduction': '<div id="app"></div>',
    '/guide/introduction': '<div id="app"></div>',
  };
  writeFileSync(path.join(dir, 'curl'), `#!${process.execPath}
const fs = require('node:fs');
const args = process.argv.slice(2);
const page = ${JSON.stringify(pages)}[new URL(args.at(-1)).pathname];
const output = args.indexOf('-o');
if (output !== -1) {
  fs.writeFileSync(args[output + 1], page ?? '404');
  process.stdout.write(page ? '200' : '404');
} else if (page) {
  process.stdout.write(page);
} else {
  process.exitCode = 22;
}
`, { mode: 0o755 });
  const script = fileURLToPath(new URL('./verify-snapshot.sh', import.meta.url));
  const run = () => spawnSync('bash', [script, 'https://docs.example.test'], {
    env: { ...process.env, PATH: `${dir}:${process.env.PATH}`, SNAPSHOT_VERSION: '' }, encoding: 'utf8',
  });
  const result = run();
  assert.equal(result.status, 0, `${result.stdout}\n${result.stderr}`);
  assert.match(result.stdout, /全部通过/);
});
