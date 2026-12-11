import { copyFileSync, globSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';
import { absoluteBodyLinks, pageKeys, unversionedPageLink } from './llms-body-links.mjs';

const ORIGIN = 'https://dev.ultikits.com';
const LOCALES = [
  { prefix: '', label: 'English', home: 'UltiKits Dev Doc', section: 'Pages' },
  { prefix: '/zh', label: '中文', home: 'UltiKits 开发文档', section: '页面' },
];

export function classifyPage(route, current, archived) {
  const [first, second] = route.slice(1, -'.md'.length).split('/');
  const zh = first === 'zh';
  const candidate = zh ? second : first;
  return {
    locale: zh ? '/zh' : '',
    version: archived.includes(candidate) ? candidate : current,
  };
}

export function rewriteArchiveLinks(body, version, keys) {
  let rewritten = '';
  let cursor = 0;
  for (const { url, start, end } of absoluteBodyLinks(body)) {
    const target = unversionedPageLink(url);
    if (!target || !keys.has(target.key)) continue;
    // Follow the versioned site routes: the locale precedes the version.
    const { locale, path, suffix } = target;
    const versionedPath = /^(?:\/|\/index)?$/.test(path) ? '' : path.replace(/^\/index(\.(?:html|md))$/, '$1');
    rewritten += `${body.slice(cursor, start)}${locale}/${version}${versionedPath}${suffix}`;
    cursor = end;
  }
  return rewritten + body.slice(cursor);
}

export function renderBundle(heading, locale, entries) {
  const links = entries.map(({ title, route }) => {
    const label = title.replace(/[\\[\]]/g, '\\$&');
    return `- [${label}](${ORIGIN}${route})`;
  });
  return {
    index: [`# ${heading}`, `## ${locale.section}`, links.join('\n')].join('\n\n') + '\n',
    full: entries.map(({ route, body }) => `<!-- Page: ${route} -->\n\n${body.trimEnd()}\n`).join('\n'),
  };
}

export function generate(dist, current, archived, versionPages) {
  const archiveKeys = new Map(archived.filter((version) => !version.endsWith('-SNAPSHOT'))
    .map((version) => [version, pageKeys(versionPages[version])]));
  const groups = new Map();
  for (const file of globSync('**/*.md', { cwd: dist }).sort()) {
    const markdown = readFileSync(join(dist, file), 'utf8');
    // The plugin writes the rewritten route into the page's leading metadata.
    const metadata = markdown.match(/^---\r?\n([\s\S]*?)\r?\n---\r?\n/);
    const route = metadata?.[1].match(/^url: (\/\S+\.md)\r?$/m)?.[1];
    if (route !== `/${file}`) continue;
    const { version, locale } = classifyPage(route, current, archived);
    const key = `${locale}/${version}`;
    const body = markdown.slice(metadata[0].length);
    const title = body.match(/^#[ \t]+(.+)$/m)?.[1].trim()
      || (body.trim() ? route.split('/').at(-1).slice(0, -3) : LOCALES.find(({ prefix }) => prefix === locale).home);
    if (!groups.has(key)) groups.set(key, []);
    const keys = archiveKeys.get(version);
    groups.get(key).push({ title, route, body: keys ? rewriteArchiveLinks(body, version, keys) : body });
  }

  const rootIndex = ['# UltiKits Developer Documentation', '## Versions'];
  for (const version of [current, ...archived]) {
    const status = version === current ? ' (current release)'
      : version.endsWith('-SNAPSHOT') ? ' (pre-release, unreleased)' : '';
    rootIndex.push(`### ${version}${status}`);
    for (const locale of LOCALES) {
      const key = `${locale.prefix}/${version}`;
      const entries = groups.get(key);
      if (!entries?.length) throw new Error(`No page Markdown for ${key}`);
      const { index, full } = renderBundle(`${locale.home} ${version}`, locale, entries);
      const dir = join(dist, key);
      mkdirSync(dir, { recursive: true });
      writeFileSync(join(dir, 'llms.txt'), index);
      writeFileSync(join(dir, 'llms-full.txt'), full);
    }
    rootIndex.push(LOCALES.map(({ prefix, label }) => {
      const base = `${ORIGIN}${prefix}/${version}`;
      return `- ${label}: [index](${base}/llms.txt) | [full text](${base}/llms-full.txt)`;
    }).join('\n'));
  }
  writeFileSync(join(dist, 'llms.txt'), `${rootIndex.join('\n\n')}\n`);
  copyFileSync(join(dist, current, 'llms-full.txt'), join(dist, 'llms-full.txt'));
  console.log(`generate-llms-per-version: generated ${groups.size} version/language bundles and the root files`);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const { CURRENT_VERSION, KNOWN_VERSIONS, VERSION_PAGES } = await import('../.vitepress/config/version-pages.generated.mjs');
  generate('.vitepress/dist', CURRENT_VERSION, KNOWN_VERSIONS, VERSION_PAGES);
}
