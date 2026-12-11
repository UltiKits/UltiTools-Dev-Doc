import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { copyFileSync, mkdirSync, mkdtempSync, readFileSync, rmSync, symlinkSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { test } from 'node:test';
import { classifyPage, generate, renderBundle, rewriteArchiveLinks } from './generate-llms-per-version.mjs';
import { pageKeys } from './llms-body-links.mjs';

const current = 'v7.0.0';
const archived = ['v6.5.0', 'v7.1.0-SNAPSHOT'];

for (const [route, version, locale] of [
  ['/index.md', current, ''],
  ['/guide/introduction.md', current, ''],
  ['/zh.md', current, '/zh'],
  ['/zh/guide/introduction.md', current, '/zh'],
  ['/v6.5.0.md', 'v6.5.0', ''],
  ['/zh/v6.5.0.md', 'v6.5.0', '/zh'],
  ['/v6.5.0/guide/introduction.md', 'v6.5.0', ''],
  ['/zh/v7.1.0-SNAPSHOT/guide/introduction.md', 'v7.1.0-SNAPSHOT', '/zh'],
  ['/guide/release-notes/v6.5.0.md', current, ''],
]) {
  test(`classifies ${route}`, () => {
    assert.deepEqual(classifyPage(route, current, archived), { version, locale });
  });
}

test('renders page titles with actual Markdown URLs and keeps each page body', () => {
  const entries = [
    { title: 'Start [here]', route: '/guide/start.md', body: '# Start\n\nHello\n' },
    { title: 'Next', route: '/guide/next.md', body: '# Next\n\n```java\nexample();\n```\n' },
  ];
  assert.deepEqual(renderBundle('v7.0.0', { section: 'Pages' }, entries), {
    index: '# v7.0.0\n\n## Pages\n\n- [Start \\[here\\]](https://dev.ultikits.com/guide/start.md)\n- [Next](https://dev.ultikits.com/guide/next.md)\n',
    full: '<!-- Page: /guide/start.md -->\n\n# Start\n\nHello\n\n<!-- Page: /guide/next.md -->\n\n# Next\n\n```java\nexample();\n```\n',
  });
});

test('versions only archived page destinations and preserves their original link syntax', () => {
  const sample = [
    '[guide](/guide/start?q=keyword#section "title") [中文](</zh/guide/start.html#节>)',
    '[home](/index.md) [中文首页](/zh/)',
    '[api](/api/version-wrapper) [other](/v6.4.0/guide/start) [asset](/assets/image.svg)',
    '[external](//example.org/guide/start) [abs](https://example.org/guide/start) [relative](./start)',
    '[missing](/guide/missing) ![image](/guide/start) `[code](/guide/start)`',
    '```markdown',
    '[example](/guide/start)',
    '```',
  ];
  const keys = pageKeys(['index', 'zh/index', 'guide/start', 'zh/guide/start', 'api/version-wrapper']);
  const expected = [
    '[guide](/v6.5.0/guide/start?q=keyword#section "title") [中文](</zh/v6.5.0/guide/start.html#节>)',
    '[home](/v6.5.0.md) [中文首页](/zh/v6.5.0)',
    ...sample.slice(2),
  ].join('\n');
  assert.equal(rewriteArchiveLinks(sample.join('\n'), 'v6.5.0', keys), expected);
  assert.equal(rewriteArchiveLinks(expected, 'v6.5.0', keys), expected);
});

test('generate groups emitted pages by version and language and skips mismatched metadata', (t) => {
  const dist = mkdtempSync(join(tmpdir(), 'llms-per-version-'));
  t.after(() => rmSync(dist, { recursive: true, force: true }));
  const add = (route, body, metadataRoute = route, eol = '\n') => {
    const target = join(dist, route);
    mkdirSync(dirname(target), { recursive: true });
    writeFileSync(target, ['---', `url: ${metadataRoute}`, '---', body].join(eol));
  };
  const pages = ['guide/start', 'zh/guide/start'];
  const link = '[same language](/guide/start)';
  add('/index.md', '');
  add('/guide/start.md', link);
  add('/zh/guide/start.md', '# 中文标题\n', '/zh/guide/start.md', '\r\n');
  add('/stray.md', '# This file must not be bundled', '/wrong.md');
  add('/v6.5.0/guide/start.md', link);
  add('/zh/v6.5.0/guide/start.md', '[同语言](/zh/guide/start)');
  add('/v7.1.0-SNAPSHOT/guide/start.md', '[snapshot](/v7.1.0-SNAPSHOT/guide/start)');
  add('/zh/v7.1.0-SNAPSHOT/guide/start.md', '[快照](/zh/v7.1.0-SNAPSHOT/guide/start)');
  generate(dist, current, archived, { 'v6.5.0': pages });
  const read = (file) => readFileSync(join(dist, file), 'utf8');
  assert.equal(read('/v7.0.0/llms-full.txt'), '<!-- Page: /guide/start.md -->\n\n'
    + link + '\n\n<!-- Page: /index.md -->\n\n\n');
  assert.equal(read('/llms-full.txt'), read('/v7.0.0/llms-full.txt'));
  assert.match(read('/llms.txt'), /^### v7\.1\.0-SNAPSHOT \(pre-release, unreleased\)$/m);
  assert.match(read('/v7.0.0/llms.txt'), /\[start\].*\n- \[UltiKits Dev Doc\]/);
  assert.match(read('/zh/v7.0.0/llms.txt'), /\[中文标题\]/);
  assert.equal(read('/v6.5.0/llms-full.txt'), '<!-- Page: /v6.5.0/guide/start.md -->\n\n[same language](/v6.5.0/guide/start)\n');
  assert.equal(read('/zh/v6.5.0/llms-full.txt'), '<!-- Page: /zh/v6.5.0/guide/start.md -->\n\n[同语言](/zh/v6.5.0/guide/start)\n');
  assert.equal(read('/v7.1.0-SNAPSHOT/llms-full.txt'), '<!-- Page: /v7.1.0-SNAPSHOT/guide/start.md -->\n\n[snapshot](/v7.1.0-SNAPSHOT/guide/start)\n');
  assert.equal(read('/zh/v7.1.0-SNAPSHOT/llms-full.txt'), '<!-- Page: /zh/v7.1.0-SNAPSHOT/guide/start.md -->\n\n[快照](/zh/v7.1.0-SNAPSHOT/guide/start)\n');
});

test('checker rejects the wrong route even when the index, full text and page counts match', (t) => {
  const root = mkdtempSync(join(tmpdir(), 'llms-check-'));
  t.after(() => rmSync(root, { recursive: true, force: true }));
  mkdirSync(join(root, 'scripts'));
  for (const file of ['version-compare.mjs', 'llms-body-links.mjs']) {
    symlinkSync(new URL(file, import.meta.url), join(root, 'scripts', file));
  }
  const checker = join(root, 'scripts/check-llms-per-version.mjs');
  copyFileSync(new URL('./check-llms-per-version.mjs', import.meta.url), checker);
  mkdirSync(join(root, '.vitepress/config'), { recursive: true });
  const dist = join(root, '.vitepress/dist');
  const expected = { 'v6.2.5': ['guide/start', 'zh/index'] };
  writeFileSync(join(root, '.vitepress/config/version-pages.generated.mjs'),
    'export const CURRENT_VERSION = "v6.2.5"; export const KNOWN_VERSIONS = []; '
    + `export const VERSION_PAGES = ${JSON.stringify(expected)};`);
  mkdirSync(join(dist, 'guide'), { recursive: true });
  writeFileSync(join(dist, 'guide/start.md'), '---\nurl: /guide/start.md\n---\n# Start\n');
  writeFileSync(join(dist, 'zh.md'), '---\nurl: /zh.md\n---\n# 中文\n');
  writeFileSync(join(dist, '_redirects'), '# no retired versions\n');
  generate(dist, 'v6.2.5', [], expected);
  const run = () => spawnSync(process.execPath, [checker], { cwd: root, encoding: 'utf8' });
  const valid = run();
  assert.equal(valid.status, 0, valid.stderr);
  writeFileSync(join(dist, 'guide/substitute.md'), '# Replacement\n');
  for (const file of ['llms-full.txt', 'v6.2.5/llms-full.txt', 'v6.2.5/llms.txt']) {
    const target = join(dist, file);
    writeFileSync(target, readFileSync(target, 'utf8').replace('/guide/start.md', '/guide/substitute.md'));
  }
  const wrong = run();
  assert.equal(wrong.status, 1, wrong.stdout);
  assert.match(wrong.stderr, /unexpected page routes for \/v6\.2\.5/);
});
