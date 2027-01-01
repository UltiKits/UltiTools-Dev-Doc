import yaml from 'js-yaml';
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

// The Markdown plugin expands Java includes but drops the home frontmatter
// and leaves named Vue slots behind. Restore the same copy for both outputs.
function renderHome(body, version, current, locale) {
  const source = version === current ? 'docs/src' : join('docs/archive', version);
  const md = readFileSync(join(source, locale, 'index.md'), 'utf8');
  const { home } = yaml.safeLoad(md.split(/^---\r?$/m)[1]);
  const base = locale + (version === current ? '' : '/' + version);
  const link = (title, href) => `[${title}](${href.replace(/^\.\//, base + '/')})`;
  const guides = home.entries.map(({ title, href, summary, experimental }) =>
    `- ${link(title, href)}${experimental ? ' (' + home.experimental + ')' : ''} — ${summary}`);
  const sections = {
    default: ['# UltiTools', home.intro, ...home.actions.map(([label, href]) => link(label, href)),
      '## /shop · ' + home.shop.title, home.shop.overview, link(home.shop.source, home.shop.href)],
    module: ['## ' + home.guides, guides.join('\n'), '## ' + home.setup, home.dependencies, '### ' + home.ways[0]],
    plugin: ['### ' + home.ways[1]],
  };
  const details = home.shop.details.map(([title, text, href]) => link(title, href) + ' — ' + text);
  const ui = link(home.ui.title, home.ui.href) + ' (' + home.experimental + ')';
  const trip = home.expedition;
  if (trip) {
    sections.camps = [...details, '## /expedition · ' + trip.title, trip.summary,
      ...trip.panels.map(([name, alt]) => '- ' + name + ' — ' + alt),
      trip.code, home.ui.summary, ui, link(...home.more), link(trip.source, trip.href)];
    for (const item of home.cases) {
      const label = link(item.title, item.href) + (item.experimental ? ' (' + home.experimental + ')' : '');
      sections[item.id] = ['### ' + label, item.summary, item.result,
        ...(item.balances ?? []).map(([name, value]) => '- ' + name + ' ' + value)];
    }
    sections[home.cases[0].id].unshift('## ' + home.examples);
  } else {
    // A snapshot can still contain the previous homepage.
    sections.form = [...details, ui, home.ui.summary];
  }
  return body.replace(/^\\?<template #(\w+)>$/gm, (_, name) => sections[name].join('\n\n'));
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
    let body = markdown.slice(metadata[0].length);
    const homeRoute = version === current ? (locale || '/index') : locale + '/' + version;
    if (route === homeRoute + '.md' && body.includes('<template #default>')) {
      body = renderHome(body, version, current, locale);
      writeFileSync(join(dist, file), metadata[0] + body);
    }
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
