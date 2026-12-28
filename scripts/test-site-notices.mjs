import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';
import { onRequestGet } from '../functions/api/[[path]].js';
import { CURRENT_VERSION } from '../functions/api/_shared/version.generated.js';

test('unindexed Javadoc names only valid versions and avoids current-version links', async (t) => {
  t.mock.method(globalThis, 'fetch', async () => new Response(null, { status: 404 }));
  globalThis.caches = { default: { match: async () => undefined } };
  t.after(() => { delete globalThis.caches; });
  for (const [version, ...rest] of [
    ['9.9.9', 'index.html'], [CURRENT_VERSION, 'index.html'],
    [CURRENT_VERSION, 'com', 'x', 'Gone.html'], ['<invalid>', 'index.html'],
  ]) {
    const request = new Request(`https://example.org/api/${version}/${rest.join('/')}`);
    const response = await onRequestGet({ request, params: { path: [version, ...rest] } });
    assert.equal(response.status, 404);
    const html = await response.text();
    assert.equal(html.includes(`UltiTools-API ${version} has not been indexed`), version !== '<invalid>');
    assert.ok(!html.includes('<invalid>'));
    assert.equal(html.includes(`href="/api/${CURRENT_VERSION}/index.html"`), version !== CURRENT_VERSION);
  }
});

test('sitemap entries and alternates omit redirected i18n stubs', () => {
  const xml = readFileSync(new URL('../.vitepress/dist/sitemap.xml', import.meta.url), 'utf8');
  for (const locale of ['', 'zh/']) {
    const base = `https://dev.ultikits.com/${locale}guide/`;
    assert.ok(xml.includes(`<loc>${base}advanced/upgrading-to-7</loc>`));
    assert.ok(!xml.includes(`${base}essentials/i18n`));
  }
});
