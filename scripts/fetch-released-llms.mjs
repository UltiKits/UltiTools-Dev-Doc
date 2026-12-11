import { createHash } from 'node:crypto';
import { mkdir, writeFile } from 'node:fs/promises';
import { dirname, join } from 'node:path';
import { setTimeout as delay } from 'node:timers/promises';
import { pathToFileURL } from 'node:url';
import { readReleaseRoutes, releasedLlmsFiles } from './released-doc-routes.mjs';

const BASE = 'https://github.com/UltiKits/UltiTools-Dev-Doc/releases/download';
const RETRY_DELAYS_MS = [2_000, 5_000, 10_000];

async function downloadAsset(url) {
  const response = await fetch(url, { signal: AbortSignal.timeout(25_000) });
  if (!response.ok) throw new Error(`${response.status} downloading ${url}`);
  return Buffer.from(await response.arrayBuffer());
}

async function verifiedRelease(version, files, download) {
  const base = `${BASE}/docs-${version}`;
  for (let attempt = 0; ; attempt++) {
    try {
      const checksums = (await download(`${base}/SHA256SUMS`)).toString('utf8');
      const entries = [...checksums.matchAll(/^([0-9a-f]{64}) [ *](\S+)\r?$/gmi)];
      return await Promise.all(files.map(async ({ releaseName }) => {
        const matches = entries.filter((entry) => entry[2] === releaseName);
        if (matches.length !== 1) throw new Error(`expected one SHA256SUMS entry for ${releaseName}`);
        const payload = await download(`${base}/${releaseName}`);
        if (createHash('sha256').update(payload).digest('hex') !== matches[0][1].toLowerCase()) {
          throw new Error(`checksum mismatch for ${releaseName}`);
        }
        return payload;
      }));
    } catch (error) {
      if (attempt === RETRY_DELAYS_MS.length) throw new Error(`${version}: ${error.message}`, { cause: error });
      console.warn(`fetch-released-llms: ${version}: ${error.message}; retry ${attempt + 1} of ${RETRY_DELAYS_MS.length}`);
      await delay(RETRY_DELAYS_MS[attempt]);
    }
  }
}

export async function fetchReleasedLlms(root = '.', { download = downloadAsset } = {}) {
  const { dist, current, archived, released, removed } = readReleaseRoutes(root);
  const missing = released.filter((version) => version !== current && !archived.includes(version));
  for (const version of missing) {
    const files = releasedLlmsFiles(version, removed.includes(version));
    const payloads = await verifiedRelease(version, files, download);
    await Promise.all(files.map(async ({ asset }, index) => {
      const file = join(dist, asset);
      await mkdir(dirname(file), { recursive: true });
      await writeFile(file, payloads[index]);
    }));
  }
  console.log(`fetch-released-llms: restored ${missing.length} release(s)`);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  try {
    await fetchReleasedLlms();
  } catch (error) {
    console.error(`fetch-released-llms: ${error.message}`);
    process.exitCode = 1;
  }
}
