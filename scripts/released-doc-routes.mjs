import { existsSync, readFileSync, readdirSync, statSync } from 'node:fs';
import { join } from 'node:path';
import { compareVersions } from './version-compare.mjs';

export const LOCALES = ['', '/zh'];
export const LLMS_NAMES = ['llms.txt', 'llms-full.txt'];
const RELEASE = /^v\d+\.\d+\.\d+$/;

export function readReleaseRoutes(root = '.') {
  const config = readFileSync(join(root, '.vitepress/config.mts'), 'utf8');
  const matches = [...config.matchAll(/^\s*current:\s*['"](v\d+\.\d+\.\d+)['"]/gm)];
  if (matches.length !== 1) throw new Error('expected exactly one release version at versionsConfig.current');
  const current = matches[0][1];
  const readManifest = (name) => JSON.parse(readFileSync(join(root, 'scripts', name), 'utf8'));
  const released = readManifest('released-doc-versions.json');
  if (!Array.isArray(released) || released.some((value) => typeof value !== 'string' || !RELEASE.test(value))
      || new Set(released).size !== released.length || !released.includes(current)) {
    throw new Error('released-doc-versions.json must list unique release versions including the current version');
  }
  const legacy = readManifest('legacy-doc-pages.json');
  const dist = join(root, '.vitepress/dist');
  const archived = readdirSync(join(root, 'docs/archive'), { withFileTypes: true })
    .filter((entry) => entry.isDirectory() && RELEASE.test(entry.name))
    .map((entry) => entry.name).sort(compareVersions);
  const removed = released.filter((version) => version !== current && Object.hasOwn(legacy, version)
    && !LOCALES.some((locale) => statSync(join(dist, locale, version), { throwIfNoEntry: false })?.isDirectory()));
  return { dist, current, released, archived, legacy, removed };
}

export function releasedLlmsFiles(version, removed) {
  return LOCALES.flatMap((locale) => LLMS_NAMES.map((name) => {
    const route = `${locale}/${version}/${name}`;
    return {
      route,
      asset: removed ? `/_llms${route}` : route,
      releaseName: name.replace('.txt', `.${locale ? 'zh' : 'en'}.txt`),
    };
  }));
}

export function removedVersionRules({ dist, archived, removed, legacy }) {
  const staticRules = [];
  const splats = [];
  const hasAsset = (route) => existsSync(join(dist, route));
  for (const version of removed) {
    const major = version.split('.')[0];
    const target = archived.findLast((entry) => entry.split('.')[0] === major);
    for (const { route, asset } of releasedLlmsFiles(version, true)) {
      if (!hasAsset(asset)) throw new Error(`missing release bundle ${asset}`);
      staticRules.push(`${route} ${asset} 200`);
    }
    for (const locale of LOCALES) {
      const source = `${locale}/${version}`;
      const destination = target ? `${locale}/${target}` : locale;
      const homeMarkdown = `${destination || '/index'}.md`;
      if (!hasAsset(`${destination}/index.html`) || !hasAsset(homeMarkdown)) {
        throw new Error(`missing redirect destination homepage ${destination}/`);
      }
      const extensions = ['', '.html', '.md'];
      for (const key of legacy[version]) {
        if (key.startsWith('zh/') !== Boolean(locale)) continue;
        const page = locale ? key.slice('zh/'.length) : key;
        if (page === 'index') continue;
        if (hasAsset(`${destination}/${page}.html`) && hasAsset(`${destination}/${page}.md`)) continue;
        for (const extension of extensions) {
          const home = extension === '.md' ? homeMarkdown : `${destination}/`;
          staticRules.push(`${source}/${page}${extension} ${home} 301`);
        }
      }
      staticRules.push(`${source} ${destination}/ 301`, `${source}.md ${homeMarkdown} 301`,
        `${source}/index.md ${homeMarkdown} 301`);
      splats.push(`${source}/* ${destination}/:splat 301`);
    }
  }
  return [...staticRules, ...splats];
}
