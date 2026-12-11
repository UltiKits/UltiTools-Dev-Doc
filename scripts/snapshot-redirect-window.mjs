import { existsSync, readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';
import { LOCALES, readReleaseRoutes } from './released-doc-routes.mjs';
import { compareVersions } from './version-compare.mjs';

const FIRST_SERVED_SNAPSHOT = 'v6.3.0';
const SPLAT_WINDOW = 10;

export function retiredSnapshots(dist, released) {
  const live = new Set(LOCALES.flatMap((locale) => {
    const dir = join(dist, locale);
    return existsSync(dir) ? readdirSync(dir, { withFileTypes: true })
      .filter((entry) => entry.isDirectory() && /^v\d+\.\d+\.\d+-SNAPSHOT$/.test(entry.name))
      .map((entry) => entry.name.slice(0, -'-SNAPSHOT'.length)) : [];
  }));
  const versions = released.filter((version) => compareVersions(version, FIRST_SERVED_SNAPSHOT) >= 0
    && !live.has(version)).sort(compareVersions);
  if (!versions.length) throw new Error(`no retired versions found at or after ${FIRST_SERVED_SNAPSHOT}`);
  return { versions, withSplats: versions.slice(-SPLAT_WINDOW) };
}

export function snapshotSplats(version) {
  const label = `${version}-SNAPSHOT`;
  return [`/${label}/zh/* /zh/:splat 301`, `/zh/${label}/* /zh/:splat 301`, `/${label}/* /:splat 301`];
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const { dist, released } = readReleaseRoutes();
  const { versions, withSplats } = retiredSnapshots(dist, released);
  const rules = new Set(readFileSync(join(dist, '_redirects'), 'utf8').split(/\r?\n/));
  for (const version of versions) {
    for (const rule of snapshotSplats(version)) {
      if (rules.has(rule) !== withSplats.includes(version)) throw new Error(`unexpected SNAPSHOT splat state: ${rule}`);
    }
  }
  console.log(`snapshot-redirect-window: ${withSplats.length} of ${versions.length} retired labels have splats`);
}
