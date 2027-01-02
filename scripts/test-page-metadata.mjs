import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { copyFileSync, mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { canonical, describe, pageMeta, sitemapItems, textWidth } from '../.vitepress/config/page-meta.mts';

const script = fileURLToPath(new URL('./check-page-metadata.mjs', import.meta.url));
const TITLES = { en: 'Docs', zh: '文档' };

test('a description skips everything that is not prose and removes the markup', () => {
  const page = ['---', 'footer: false', '---', '', '# Title', '', '::: warning Old', 'Not this.', ':::', '',
    'Published: 2027-01-01 (UTC)', '', '| a | b |', '|---|---|', '', '```java', 'int notThis;', '```', '', '- Nor this.', '',
    '<Badge type="info" text="7.1+" /> Use `List<String>` in a [**list**](./list) to keep the names of all players who are online.',
    'See [another page](./other) for more.', 'For example:', '', '## Section', '', 'Later text.'].join('\r\n');
  assert.equal(describe(page, 'en'), 'Use List<String> in a list to keep the names of all players who are online.');
});

test('a page that starts with a section uses the first prose below it', () => {
  assert.equal(describe('# Title\n\n## Section\n\nThe first text of this page.\n\nMore.\n', 'en'), 'The first text of this page.');
  assert.equal(describe('# Title\n\n| a |\n|---|\n', 'en'), '');
});

test('a long sentence is cut between words, in both languages', () => {
  const en = describe(`# T\n\n${'word '.repeat(60)}end.`, 'en');
  assert.ok(en.length <= 160 && en.endsWith('word…'), en);
  const zh = describe(`# 题\n\n${'这里有八个汉字，'.repeat(20)}完。`, 'zh');
  assert.ok(textWidth(zh, 'zh') <= 80 && zh.endsWith('汉字…'), zh);
});

test('addresses have no suffix and a home page ends with a slash', () => {
  assert.deepEqual(['index.md', 'zh/index.md', 'guide/quick-start.html', 'zh/v6.5.0/'].map(canonical),
    ['', 'zh/', 'guide/quick-start', 'zh/v6.5.0/']);
});

test('the sitemap connects languages and never versions', () => {
  const items = sitemapItems(['a.html', 'zh/a.html', 'v6.5.0/a.html', 'only.html', 'v9.0.0-SNAPSHOT/a.html', 'guide/essentials/i18n.html']
    .map((url) => ({ url, links: [{ lang: 'en-US', url: 'v6.5.0/a.html' }] })));
  assert.deepEqual(items.map(({ url }) => url), ['a', 'zh/a', 'v6.5.0/a', 'only']);
  assert.deepEqual(items[0].links, [{ lang: 'en', url: 'a' }, { lang: 'zh', url: 'zh/a' }, { lang: 'x-default', url: 'a' }]);
  assert.deepEqual(items[1].links, items[0].links);
  assert.ok(!items[2].links && !items[3].links);
});

function meta(relativePath, filePath, frontmatter = {}) {
  const result = pageMeta({ relativePath, filePath, frontmatter, title: 'Quick Start' }, TITLES);
  const find = (key) => result.frontmatter.head.filter(([, tag]) => [tag.rel, tag.property, tag.name].includes(key)).map(([, tag]) => tag.href ?? tag.content);
  return { ...result, find };
}

test('an archived page names itself and carries its version', () => {
  const { titleTemplate, description, find } = meta('zh/v6.5.0/guide/quick-start.md', 'archive/v6.5.0/zh/guide/quick-start.md');
  assert.equal(titleTemplate, ':title (v6.5.0) | 文档');
  assert.match(description, /^UltiTools 6\.5\.0 文档：/);
  assert.deepEqual(find('canonical'), ['https://dev.ultikits.com/zh/v6.5.0/guide/quick-start']);
  assert.deepEqual(find('alternate'), ['v6.5.0/guide/quick-start', 'zh/v6.5.0/guide/quick-start', 'v6.5.0/guide/quick-start']
    .map((url) => `https://dev.ultikits.com/${url}`));
});

test('a description that is written for the current version is cut to make room for the version', () => {
  const { description } = meta('v6.5.0/guide/quick-start.md', 'archive/v6.5.0/guide/quick-start.md', { description: 'word '.repeat(32).trim() });
  assert.ok(description.length <= 160 && /^UltiTools 6\.5\.0 docs: word .*word…$/.test(description), description);
});

test('snapshots and redirected pages have no address, and existing head tags stay', () => {
  const head = [['meta', { name: 'robots', content: 'noindex' }]];
  for (const relativePath of ['v9.0.0-SNAPSHOT/guide/quick-start.md', 'guide/essentials/i18n.md']) {
    const frontmatter = { head };
    const { find } = meta(relativePath, 'src/guide/quick-start.md', frontmatter);
    assert.deepEqual([...find('canonical'), ...find('alternate'), ...find('og:url')], []);
    assert.deepEqual(find('robots'), ['noindex']);
    assert.equal(find('og:title').length, 1);
    assert.equal(frontmatter.head.length, 1, 'the frontmatter that VitePress caches is not changed');
  }
});

/** Runs the check on a small correct build after `change` has edited its files. */
function check(t, change = () => {}) {
  const dist = mkdtempSync(path.join(tmpdir(), 'page-metadata-'));
  t.after(() => rmSync(dist, { recursive: true, force: true }));
  const origin = 'https://dev.ultikits.com/';
  const files = { '_redirects': '/old /a 301\n', '404.html': '<head><title>404</title></head>' };
  const alternates = (tag) => [['en', 'a'], ['zh', 'zh/a'], ['x-default', 'a']]
    .map(([lang, url]) => `<${tag} rel="alternate" hreflang="${lang}" href="${origin}${url}"${tag === 'link' ? '' : '/'}>`).join('');
  const page = (url, zh) => {
    const description = `${url} ${zh ? '这是一句足够长的页面描述，说明这一页讲的是什么内容。' : 'A description that is long enough to say what this page is about.'}`;
    return `<head><title>${url}</title><meta name="description" content="${description}">`
      + Object.entries({
        'og:type': 'article', 'og:site_name': 'Docs', 'og:title': url, 'og:description': description, 'og:locale': zh ? 'zh_CN' : 'en_US',
        'og:image': `${origin}social-${zh ? 'zh' : 'en'}.png`, 'og:image:width': 1200, 'og:image:height': 630, 'og:url': origin + url,
      }).map(([property, content]) => `<meta property="${property}" content="${content}">`).join('')
      + `<meta name="twitter:card" content="summary_large_image"><link rel="canonical" href="${origin}${url}">${alternates('link')}</head>`;
  };
  files['a.html'] = page('a', false);
  files['zh/a.html'] = page('zh/a', true);
  files['sitemap.xml'] = `<urlset>${['a', 'zh/a'].map((url) => `<url><loc>${origin}${url}</loc>${alternates('xhtml:link')}</url>`).join('')}</urlset>`;
  change(files);
  for (const name of ['social-en.png', 'social-zh.png']) {
    copyFileSync(fileURLToPath(new URL(`../docs/public/${name}`, import.meta.url)), path.join(dist, name));
  }
  for (const [name, text] of Object.entries(files)) {
    mkdirSync(path.dirname(path.join(dist, name)), { recursive: true });
    writeFileSync(path.join(dist, name), text);
  }
  const { status, stdout } = spawnSync(process.execPath, [script, dist], { encoding: 'utf8' });
  return { status, stdout };
}

test('the check accepts a correct build', (t) => {
  const { status, stdout } = check(t);
  assert.equal(status, 0, stdout);
  assert.match(stdout, /2 pages, 2 sitemap entries, 2 images, 0 problems/);
});

const replace = (file, from, to) => (files) => {
  assert.ok(files[file].includes(from), from);
  files[file] = files[file].replace(from, to);
};
for (const [name, change, message] of [
  ['an empty description', (files) => { files['a.html'] = files['a.html'].replace(/(name="description" content=")[^"]*/, '$1'); }, /a\.html: expected one description tag/],
  ['a repeated title', replace('zh/a.html', '<title>zh/a', '<title>a'), /zh\/a\.html: same title as a\.html/],
  ['a repeated description', (files) => { files['b.html'] = files['a.html']; }, /b\.html: same description as a\.html/],
  ['a canonical address with a suffix', replace('a.html', 'rel="canonical" href="https://dev.ultikits.com/a"', 'rel="canonical" href="https://dev.ultikits.com/a.html"'), /a\.html: expected one canonical address/],
  ['a page that is missing from the sitemap', replace('sitemap.xml', '<loc>https://dev.ultikits.com/a<', '<loc>https://dev.ultikits.com/c<'), /a\.html: https:\/\/dev\.ultikits\.com\/a is not in the sitemap/],
  ['a one-way language link', replace('zh/a.html', 'hreflang="en" href="https://dev.ultikits.com/a"', 'hreflang="en" href="https://dev.ultikits.com/b"'), /zh\/a\.html: language links in the page/],
  ['a wrong language link in the sitemap', replace('sitemap.xml', 'hreflang="zh" href="https://dev.ultikits.com/zh/a"', 'hreflang="zh" href="https://dev.ultikits.com/zh/b"'), /a\.html: language links in the sitemap/],
  ['a missing image', replace('a.html', 'social-en.png', 'missing.png'), /a\.html: the image .*missing\.png does not exist/],
  ['the image of the other language', replace('zh/a.html', 'social-zh.png', 'social-en.png'), /zh\/a\.html: the image .*social-en\.png is not the one for zh/],
  ['a noindex on an ordinary page', replace('a.html', '</head>', '<meta name="robots" content="noindex"></head>'), /a\.html: noindex hides this page/],
  ['a sharing title of another page', replace('a.html', 'property="og:title" content="a"', 'property="og:title" content="b"'), /a\.html: og:title is not the title/],
  ['a canonical address on a redirected page', (files) => { files['_redirects'] = '/a /b 301\n'; }, /a\.html: a page that is not for search engines/],
]) {
  test(`the check reports ${name}`, (t) => {
    const { status, stdout } = check(t, change);
    assert.equal(status, 1, stdout);
    assert.match(stdout, message);
  });
}
