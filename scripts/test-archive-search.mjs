import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';
import { runInNewContext } from 'node:vm';
import test from 'node:test';
import { loadLocalSearchIndex } from 'vitepress/dist/client/theme-default/support/local-search.js';

// Follow the built search box's locale imports, since chunk names are hashed.
const dist = new URL('../.vitepress/dist/', import.meta.url);
const chunks = new URL('assets/chunks/', dist);
const box = readdirSync(chunks).find(name => name.startsWith('VPLocalSearchBox.'));
const script = readFileSync(new URL(box, chunks), 'utf8');
const archives = readdirSync(new URL('../docs/archive/', import.meta.url), { withFileTypes: true })
  .filter(entry => entry.isDirectory())
  .flatMap(({ name }) => [name, `zh/${name}`]);
const locales = new Set(['root', 'zh', ...archives]);
const imports = script.matchAll(/"?([\w.\/-]+)"?:\(\)=>[^,]*?import\([`'"](.+?)[`'"]\)/g);
const indexes = new Map();
for (const [, locale, file] of imports) {
  if (!locales.has(locale)) continue;
  indexes.set(locale, (await import(new URL(file, chunks))).default);
}

// Use the same serialized options as VPLocalSearchBox, including callbacks.
const metadata = readdirSync(chunks).find(name => name.startsWith('metadata.'));
const window = {};
runInNewContext(readFileSync(new URL(metadata, chunks), 'utf8'), { window });
const { miniSearch } = window.__VP_SITE_DATA__.themeConfig.search.options;

test('Chinese archive search finds the synchronous event section for 线程', () => {
  const page = 'zh/v6.5.0/guide/advanced/module-eventbus.html';
  const html = readFileSync(new URL(page, dist), 'utf8');
  assert.match(html, /id="同步发布"[^]*?处理器在调用线程上按优先级顺序执行/);
  const index = loadLocalSearchIndex(indexes.get('zh/v6.5.0'), miniSearch);
  const hits = index.search('线程');
  // VPLocalSearchBox displays only the first 16 results.
  const rank = hits.findIndex(hit => hit.id === `/${page}#同步发布`) + 1;
  assert.ok(rank > 0 && rank <= 16,
    `Expected 同步发布 in the first 16 results for 线程, got ${rank || 'no match'} of ${hits.length}`);
});

test('each search index contains only its own language and version', () => {
  for (const locale of locales) {
    assert.ok(indexes.has(locale), `Missing search index for ${locale}`);
    const ids = Object.values(JSON.parse(indexes.get(locale)).documentIds);
    assert.ok(ids.length > 0, locale);
    for (const id of ids) {
      const route = id.match(/^\/((?:zh\/)?v[\d.]+(?:-SNAPSHOT)?|zh)\//)?.[1] ?? 'root';
      assert.equal(route, locale, id);
    }
  }
});

for (const [locale, features, upgrades, releases] of [
  ['zh', ['数据存储', '定时任务', '依赖注入', '事务', '经济'], ['升级到 7'], ['发布说明', '7.12.1', '7.12.1 数据存储']],
  ['root', ['data storage', 'scheduled tasks', 'transactions', 'economy'], ['upgrade to 7', 'migrate to 7', 'API 7'], ['release notes', '7.12.1']]
]) {
  const index = loadLocalSearchIndex(indexes.get(locale), miniSearch);
  for (const query of [...features, ...upgrades, ...releases]) {
    test(`${locale} search ranking for ${query}`, () => {
      const ids = index.search(query).slice(0, 3).map(hit => hit.id);
      assert.equal(ids.length, 3);
      if (!releases.includes(query)) {
        assert.match(ids[0], /\/guide\//);
        const limit = upgrades.includes(query) ? 1 : 3;
        for (const id of ids.slice(0, limit)) assert.doesNotMatch(id, /\/release-notes\/|#moved$/);
      } else {
        assert.match(ids[0], /\/release-notes\//);
        if (query.includes('7.12.1')) assert.match(ids[0], /\/7\.12\.1\.html/);
      }
    });
  }
}
