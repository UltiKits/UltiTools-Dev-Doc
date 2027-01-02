#!/usr/bin/env node
// Checks what search engines and link previews read from every built page:
//   - the title and the description are there and no other page has the same;
//   - the description is long enough to say something and short enough to show;
//   - the canonical address is the page's own and is listed in the sitemap;
//   - the English and the Chinese version name each other, in the page and in the sitemap;
//   - the sharing tags are there and the image exists in the stated size.
// Snapshot pages and permanently redirected pages must not have a canonical address.
//
// Usage: node scripts/check-page-metadata.mjs [dist directory]
// Exit codes: 0 no problem, 1 problems found, 2 nothing to check.

import { existsSync, globSync, readFileSync } from 'node:fs';
import path from 'node:path';

const ORIGIN = 'https://dev.ultikits.com/';
const LENGTH = { en: [50, 165], zh: [20, 85] };
const dist = process.argv[2] ?? '.vitepress/dist';

if (!existsSync(path.join(dist, 'sitemap.xml'))) {
  console.error(`check-page-metadata: no sitemap.xml in ${dist}; run npm run build first`);
  process.exit(2);
}

const decode = (text) => text.replace(/&quot;/g, '"').replace(/&#39;/g, "'")
  .replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&amp;/g, '&');
const attributes = (tag) => Object.fromEntries([...tag.matchAll(/([\w:-]+)="([^"]*)"/g)]
  .map(([, name, value]) => [name, decode(value)]));
// A Chinese character takes the width of two Latin ones.
const width = (text, language) => language === 'en' ? text.length
  : [...text].reduce((sum, char) => sum + (char.codePointAt(0) < 0x2000 ? 0.5 : 1), 0);
const languageSet = (links) => links.map(({ hreflang, href }) => `${hreflang} ${href}`).sort().join(', ');

const problems = [];
const report = (file, text) => problems.push(`${file}: ${text}`);

const sitemap = new Map();
for (const [, entry] of readFileSync(path.join(dist, 'sitemap.xml'), 'utf8').matchAll(/<url>(.*?)<\/url>/gs)) {
  const loc = decode(entry.match(/<loc>(.*?)<\/loc>/)[1]);
  if (sitemap.has(loc)) report('sitemap.xml', `${loc} is listed twice`);
  sitemap.set(loc, [...entry.matchAll(/<xhtml:link [^>]*>/g)].map(([tag]) => attributes(tag)));
}

const redirected = new Set(readFileSync(path.join(dist, '_redirects'), 'utf8').split(/\r?\n/)
  .map((line) => line.trim().split(/\s+/))
  .filter(([source, , status]) => source.startsWith('/') && status === '301')
  .map(([source]) => source.slice(1)));

/** Width and height of a PNG file. */
function pngSize(file) {
  const bytes = readFileSync(file);
  return bytes.toString('latin1', 1, 4) === 'PNG' ? [bytes.readUInt32BE(16), bytes.readUInt32BE(20)] : [];
}

const pages = new Map();
const images = new Map();
// The pages in dist/_llms and the version folders hold no HTML, and 404.html is not a page of the site.
for (const file of globSync('**/*.html', { cwd: dist }).sort()) {
  const html = readFileSync(path.join(dist, file), 'utf8');
  const head = html.slice(0, html.indexOf('</head>'));
  if (path.basename(file) === '404.html') continue;
  const language = file.startsWith('zh/') ? 'zh' : 'en';
  const metas = [...head.matchAll(/<meta [^>]*>/g)].map(([tag]) => attributes(tag));
  const links = [...head.matchAll(/<link [^>]*>/g)].map(([tag]) => attributes(tag));
  /** The value of a tag that must be there exactly once. */
  const single = (key) => {
    const values = metas.filter(({ name, property }) => (name ?? property) === key).map(({ content }) => content);
    if (values.length !== 1 || !values[0]) report(file, `expected one ${key} tag with a value, found ${values.length}`);
    return values[0] ?? '';
  };

  const url = ORIGIN + file.replace(/\.html$/, '').replace(/(^|\/)index$/, '$1');
  const snapshot = /(^|\/)v[\d.]+-SNAPSHOT\//.test(file);
  const listed = !snapshot && !redirected.has(url.slice(ORIGIN.length));
  const canonicals = links.filter(({ rel }) => rel === 'canonical').map(({ href }) => href);
  const alternates = links.filter(({ rel, hreflang }) => rel === 'alternate' && hreflang);
  const description = single('description');
  pages.set(url, { file, language, listed, alternates, description, title: decode(head.match(/<title>(.*?)<\/title>/s)?.[1] ?? '') });

  const [min, max] = LENGTH[language];
  const size = width(description, language);
  if (description && (size < min || size > max)) {
    report(file, `the description is ${size} wide, not ${min} to ${max}: write a "description" in the frontmatter`);
  }
  for (const key of ['og:type', 'og:site_name', 'twitter:card']) single(key);
  if (!pages.get(url).title.startsWith(single('og:title'))) report(file, 'og:title is not the title of the page');
  if (single('og:description') !== description) report(file, 'og:description differs from the description');
  if (single('og:locale') !== (language === 'zh' ? 'zh_CN' : 'en_US')) report(file, 'og:locale is not the language of the page');

  const image = single('og:image');
  const imageFile = path.join(dist, image.replace(ORIGIN, ''));
  if (image && !images.has(image)) images.set(image, image.startsWith(ORIGIN) && existsSync(imageFile) ? pngSize(imageFile) : undefined);
  if (image && !images.get(image)) report(file, `the image ${image} does not exist`);
  else if (image && images.get(image).join() !== [single('og:image:width'), single('og:image:height')].join()) {
    report(file, `the image ${image} is not a PNG of the stated size`);
  } else if (image && image !== `${ORIGIN}social-${language}.png`) report(file, `the image ${image} is not the one for ${language}`);

  const noindex = metas.some(({ name, content }) => name === 'robots' && /noindex/.test(content));
  if (listed) {
    if (noindex) report(file, 'noindex hides this page from search results');
    if (canonicals.join() !== url) report(file, `expected one canonical address ${url}, found ${canonicals.join(', ') || 'none'}`);
    if (single('og:url') !== url) report(file, `og:url is not ${url}`);
    if (!sitemap.has(url)) report(file, `${url} is not in the sitemap`);
  } else {
    if (canonicals.length || alternates.length || sitemap.has(url)) report(file, 'a page that is not for search engines has a canonical address, language links or a sitemap entry');
    if (snapshot && !noindex) report(file, 'a snapshot page has no noindex');
  }
}

if (!pages.size) {
  console.error(`check-page-metadata: no pages in ${dist}`);
  process.exit(2);
}

for (const url of sitemap.keys()) {
  if (!pages.has(url)) report('sitemap.xml', `${url} is not a page of this build`);
}

for (const key of ['title', 'description']) {
  const seen = new Map();
  for (const { file, [key]: value } of pages.values()) {
    if (!value) { if (key === 'title') report(file, 'no title'); continue; }
    if (seen.has(value)) report(file, `same ${key} as ${seen.get(value)}: ${value}`);
    else seen.set(value, file);
  }
}

// Comparing each page with the links its pair must have makes the links two-way.
for (const [url, { file, listed, alternates }] of pages) {
  if (!listed) continue;
  const route = url.slice(ORIGIN.length).replace(/^zh\//, '');
  const [en, zh] = [ORIGIN + route, `${ORIGIN}zh/${route}`];
  const paired = pages.get(en)?.listed && pages.get(zh)?.listed;
  const expected = languageSet(paired ? [{ hreflang: 'en', href: en }, { hreflang: 'zh', href: zh }, { hreflang: 'x-default', href: en }] : []);
  for (const [place, links] of [['the page', alternates], ['the sitemap', sitemap.get(url) ?? []]]) {
    const found = languageSet(links);
    if (found !== expected) report(file, `language links in ${place}: expected ${expected || 'none'}, found ${found || 'none'}`);
  }
}

const shown = problems.slice(0, 60);
for (const problem of shown) console.log(problem);
if (problems.length > shown.length) console.log(`… and ${problems.length - shown.length} more`);
console.log(`check-page-metadata: ${pages.size} pages, ${sitemap.size} sitemap entries, ${images.size} images, ${problems.length} problems`);
process.exit(problems.length ? 1 : 0);
