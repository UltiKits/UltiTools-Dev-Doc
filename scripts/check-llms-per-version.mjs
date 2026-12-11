import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { compareVersions } from './version-compare.mjs';
import { absoluteBodyLinks, pageKeys, unversionedPageLink } from './llms-body-links.mjs';
import { CURRENT_VERSION, KNOWN_VERSIONS, VERSION_PAGES } from '../.vitepress/config/version-pages.generated.mjs';

const dist = '.vitepress/dist';
const read = (route) => {
  const file = join(dist, route);
  assert.ok(existsSync(file), `missing ${route}`);
  const content = readFileSync(file, 'utf8');
  assert.ok(content.trim(), `empty ${route}`);
  return content;
};

try {
  const withAlpha = process.argv.includes('--with-alpha');
  const snapshots = KNOWN_VERSIONS.filter((version) => version.endsWith('-SNAPSHOT'));
  assert.equal(snapshots.length, withAlpha ? 1 : 0, 'unexpected number of SNAPSHOT versions');
  const versions = [CURRENT_VERSION, ...KNOWN_VERSIONS];
  const rootIndex = read('/llms.txt');
  assert.ok(rootIndex.split('\n').includes(`### ${CURRENT_VERSION} (current release)`), 'root index does not identify the current release');
  for (const version of snapshots) {
    assert.ok(rootIndex.split('\n').includes(`### ${version} (pre-release, unreleased)`), `root index does not flag ${version} as unreleased`);
  }
  const rootLinks = new Set([...rootIndex.matchAll(/\]\(https:\/\/[^/]+(\/[^)]+)\)/g)].map((match) => match[1]));
  let bundles = 0;
  let pages = 0;
  for (const version of versions) {
    for (const locale of ['', '/zh']) {
      const bundle = `${locale}/${version}`;
      const index = read(`${bundle}/llms.txt`);
      const full = read(`${bundle}/llms-full.txt`);
      if (version !== CURRENT_VERSION && !version.endsWith('-SNAPSHOT')) {
        const keys = pageKeys([...VERSION_PAGES[version], ...VERSION_PAGES[CURRENT_VERSION]]);
        const unprefixed = absoluteBodyLinks(full).filter(({ url }) => keys.has(unversionedPageLink(url)?.key));
        assert.equal(unprefixed.length, 0,
          `${bundle}/llms-full.txt has ${unprefixed.length} unversioned page link(s); first: ${unprefixed[0]?.url}`);
      }
      for (const name of ['llms.txt', 'llms-full.txt']) {
        assert.ok(rootLinks.has(`${bundle}/${name}`), `root index is missing ${bundle}/${name}`);
      }
      const headers = [...full.matchAll(/^<!-- Page: (\/[\S]+\.md) -->$/gm)].map((match) => match[1]);
      assert.ok(headers.length, `no page URL headers in ${bundle}/llms-full.txt`);
      const versionPrefix = version === CURRENT_VERSION ? '' : `/${version}`;
      const expected = VERSION_PAGES[version]
        .filter((page) => page.startsWith('zh/') === Boolean(locale))
        .map((page) => {
          const localPage = locale ? page.slice('zh/'.length) : page;
          const prefix = `${locale}${versionPrefix}`;
          return `${localPage === 'index' && prefix ? prefix : `${prefix}/${localPage}`}.md`;
        });
      const missing = new Set(expected).difference(new Set(headers));
      const extra = new Set(headers).difference(new Set(expected));
      assert.ok(!missing.size && !extra.size,
        `unexpected page routes for ${bundle}; missing: ${[...missing].join(', ')}; extra: ${[...extra].join(', ')}`);
      assert.equal(new Set(headers).size, headers.length, `duplicate page headers in ${bundle}/llms-full.txt`);
      const links = [...index.matchAll(/^\s*- \[.*\]\((?:https:\/\/[^/]+)?(\/\S+\.md)\)$/gm)].map((match) => match[1]);
      assert.deepEqual(links, headers, `index and full bundle differ for ${bundle}`);
      for (const route of headers) {
        const parts = route.slice(1, -'.md'.length).split('/');
        const pageLocale = parts[0] === 'zh' ? `/${parts.shift()}` : '';
        const explicitVersion = /^v\d+\.\d+\.\d+(?:-SNAPSHOT)?$/.test(parts[0]);
        const pageVersion = explicitVersion ? parts[0] : CURRENT_VERSION;
        assert.equal(`${pageLocale}/${pageVersion}`, bundle, `wrong version or language for ${route} in ${bundle}`);
        assert.ok(existsSync(join(dist, route)), `missing linked Markdown ${route}`);
      }
      if (version === CURRENT_VERSION && locale === '') {
        assert.equal(read('/llms-full.txt') === full, true, 'root full bundle differs from current English');
      }
      bundles++;
      pages += headers.length;
    }
  }
  const rules = read('/_redirects').split('\n').filter((line) => line.startsWith('/'))
    .map((line) => line.trim().split(/\s+/));
  const firstRule = (url) => rules.find(([source]) => source.endsWith('/*')
    ? url.startsWith(source.slice(0, -1)) : url === source);
  for (const version of versions.filter((v) => !v.endsWith('-SNAPSHOT') && compareVersions(v, 'v6.3.0') >= 0)) {
    for (const name of ['llms.txt', 'llms-full.txt']) {
      for (const [source, target] of [
        [`/${version}-SNAPSHOT/${name}`, `/${version}/${name}`],
        [`/zh/${version}-SNAPSHOT/${name}`, `/zh/${version}/${name}`],
        [`/${version}-SNAPSHOT/zh/${name}`, `/zh/${version}/${name}`],
      ]) {
        assert.deepEqual(firstRule(source), [source, target, '301'], `wrong first redirect for ${source}`);
      }
    }
  }
  for (const label of ['v999.999.999-SNAPSHOT', ...snapshots]) {
    for (const prefix of [`/${label}`, `/zh/${label}`, `/${label}/zh`]) {
      for (const name of ['llms.txt', 'llms-full.txt']) {
        assert.equal(firstRule(`${prefix}/${name}`), undefined, `unexpected redirect for ${prefix}/${name}`);
      }
    }
  }
  console.log(`check-llms-per-version: ${bundles} bundles, ${pages} page URLs passed (${withAlpha ? snapshots[0] : 'no SNAPSHOT'})`);
} catch (error) {
  console.error(`check-llms-per-version: ${error.message}`);
  process.exitCode = 1;
}
