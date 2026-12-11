import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { copyFileSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, renameSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { parseArgs } from 'node:util';

const stable = /^v(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)$/;
const versionPrefix = /^(?:zh[/_])?(v\d+\.\d+\.\d+(?:-SNAPSHOT)?)(?=[/_.]|$)/;
const pageChunk = /^assets\/[^/]+\.md\.[^/]+\.js$/;
const excluded = new Set(['_headers', '_redirects', 'hashmap.json', 'robots.txt', 'sitemap.xml', 'llms.txt', 'llms-full.txt']);
const checksum = (path) => createHash('sha256').update(readFileSync(path)).digest('hex');
const writeJson = (path, data) => writeFileSync(path, `${JSON.stringify(data, null, 2)}\n`);

function releasePlan(requested) {
  const config = readFileSync('.vitepress/config.mts', 'utf8');
  const matches = [...config.matchAll(/^\s*current:\s*(['"])(v\d+\.\d+\.\d+)\1\s*,?\s*$/gm)];
  if (matches.length !== 1) throw new Error('Expected one stable versionsConfig.current in .vitepress/config.mts');
  const current = matches[0][2];
  const listPath = 'scripts/released-doc-versions.json';
  const releases = JSON.parse(readFileSync(listPath, 'utf8'));
  if (!Array.isArray(releases) || releases.some((version) => typeof version !== 'string' || !stable.test(version)) || new Set(releases).size !== releases.length) {
    throw new Error(`${listPath} must contain distinct stable version names (vX.Y.Z)`);
  }
  const versions = requested === undefined ? [current] : requested.split(',').map((version) => version.trim());
  for (const version of [current, ...versions]) {
    if (!releases.includes(version)) throw new Error(`${version || '(empty version)'} is missing from ${listPath}`);
  }
  if (new Set(versions).size !== versions.length) throw new Error('Requested versions must be distinct');
  return { current, versions };
}

function listFiles(dir, prefix = '') {
  return readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
    const path = `${prefix}${entry.name}`;
    if (entry.isDirectory()) return listFiles(join(dir, entry.name), `${path}/`);
    if (entry.isFile()) return [path];
    throw new Error(`Not a regular build artifact: ${path}`);
  });
}

function packagePlan(dist, files, hashes, version, current) {
  const latest = version === current;
  const includesPage = (path) => {
    const pathVersion = path.match(versionPrefix)?.[1];
    return latest ? pathVersion === undefined || pathVersion === version : pathVersion === version;
  };
  const pageHashes = Object.fromEntries(Object.entries(hashes).filter(([page]) => includesPage(page)));
  if (Object.keys(pageHashes).length === 0) throw new Error(`${version}: no pages in hashmap.json`);

  const selected = new Set([...files].filter((path) => {
    if (excluded.has(path) || path.startsWith('_llms/') || pageChunk.test(path)) return false;
    if (latest) return includesPage(path);
    return includesPage(path) || (!path.match(versionPrefix) && (path.startsWith('assets/') || (!path.includes('/') && !/\.(?:html|md)$/.test(path))));
  }));
  for (const [page, hash] of Object.entries(pageHashes)) {
    for (const suffix of ['.js', '.lean.js']) {
      const path = `assets/${page}.${hash}${suffix}`;
      if (!files.has(path)) throw new Error(`${version}: missing page chunk ${path}`);
      selected.add(path);
    }
  }

  const bundles = {};
  for (const [locale, prefix] of [['en', ''], ['zh', 'zh/']]) {
    const index = `${prefix}${latest ? '' : `${version}/`}index.html`;
    if (!selected.has(index)) throw new Error(`${version}: missing ${index}`);
    for (const kind of ['llms', 'llms-full']) {
      const path = `${prefix}${version}/${kind}.txt`;
      if (!selected.has(path) || statSync(join(dist, path)).size === 0) throw new Error(`${version}: missing or empty ${path}`);
      bundles[`${kind}.${locale}.txt`] = path;
    }
  }

  for (const path of selected) {
    if (!path.endsWith('.html')) continue;
    const html = readFileSync(join(dist, path), 'utf8');
    for (const [, asset] of html.matchAll(/\s(?:src|href)=["']\/(assets\/[^"'?#]+)(?:[?#][^"']*)?["']/g)) {
      if (!selected.has(decodeURIComponent(asset))) throw new Error(`${version}: ${path} references missing asset /${asset}`);
    }
  }
  return { selected, pageHashes, bundles, latest };
}

function readme(version, current, target) {
  return `# UltiTools documentation ${version}

## English

Extract the ZIP, open a terminal in this directory, and run:

\`\`\`sh
python3 -m http.server -d site 8080
\`\`\`

Then open <http://localhost:8080/>. You can also serve the same directory with \`npx serve site\`.
Do not open \`index.html\` directly: the site loads resources from absolute paths.
This package contains one version. The version switcher and links to other versions can return 404.
Without a server, read the rendered \`site/**/*.md\` pages or the \`llms-full.en.txt\` and \`llms-full.zh.txt\` Release attachments.

## 简体中文

解压后，在本目录打开终端，运行 \`python3 -m http.server -d site 8080\`，再访问 <http://localhost:8080/>。
也可以运行 \`npx serve site\`。站点使用绝对路径加载资源，不能直接打开 \`index.html\`。
本包只包含一个版本。版本切换器和指向其他版本的链接可能返回 404。
如果不启动服务，可以直接阅读 \`site/**/*.md\` 中生成的页面，或发布附件 \`llms-full.en.txt\` 和 \`llms-full.zh.txt\`。

## Build provenance / 构建来源

- Commit / 提交：\`${target}\`
- \`versionsConfig.current\`：\`${current}\`
- Build time (UTC) / 构建时间（UTC）：${new Date().toISOString()}
- Node.js：\`${process.version}\`
`;
}

function writePackage(dist, output, plan, version, current, target) {
  const name = `ultitools-docs-${version}`;
  const staging = mkdtempSync(join(output, '.package-'));
  try {
    const bundleRoot = join(staging, name);
    const site = join(bundleRoot, 'site');
    const attachments = join(staging, version);
    mkdirSync(attachments);
    for (const path of plan.selected) {
      const destination = join(site, path);
      mkdirSync(dirname(destination), { recursive: true });
      copyFileSync(join(dist, path), destination);
    }
    if (!plan.latest) {
      writeFileSync(join(site, 'index.html'), `<!doctype html><html lang="en"><meta charset="utf-8"><title>UltiTools ${version}</title><meta http-equiv="refresh" content="0; url=/${version}/"><a href="/${version}/">English</a> · <a href="/zh/${version}/" lang="zh">简体中文</a></html>\n`);
    }
    writeJson(join(site, 'hashmap.json'), plan.pageHashes);
    writeFileSync(join(bundleRoot, 'README.md'), readme(version, current, target));
    const manifest = Object.fromEntries(listFiles(bundleRoot).sort().map((path) => [path, checksum(join(bundleRoot, path))]));
    writeJson(join(bundleRoot, 'MANIFEST.json'), { files: manifest });

    const zip = `${name}.zip`;
    execFileSync('zip', ['-qr', join(attachments, zip), name], { cwd: staging, stdio: 'inherit' });
    for (const [filename, path] of Object.entries(plan.bundles)) copyFileSync(join(dist, path), join(attachments, filename));
    const files = [zip, ...Object.keys(plan.bundles)];
    writeFileSync(join(attachments, 'SHA256SUMS'), files.map((file) => `${checksum(join(attachments, file))}  ${file}\n`).join(''));
    writeJson(join(attachments, 'release.json'), { version, target, latest: plan.latest });
    renameSync(attachments, join(output, version));
  } finally {
    rmSync(staging, { recursive: true, force: true });
  }
}

function main() {
  const { values } = parseArgs({ options: {
    'check-list': { type: 'boolean' },
    'dry-run': { type: 'boolean' },
    output: { type: 'string' },
    source: { type: 'string' },
    versions: { type: 'string' },
  } });
  const { current, versions } = releasePlan(values.versions);
  if (values['check-list']) {
    console.log(current);
    return;
  }
  const dryRun = values['dry-run'];
  if (!dryRun && !values.output) throw new Error('Specify --output <directory> or --dry-run');
  const target = dryRun ? null : (values.source ?? execFileSync('git', ['rev-parse', 'HEAD'], { encoding: 'utf8' }).trim());
  if (!dryRun && !/^[a-f0-9]{40}$/.test(target)) throw new Error('Expected a full source commit SHA');

  const dist = resolve('.vitepress/dist');
  const files = new Set(listFiles(dist));
  const hashes = JSON.parse(readFileSync(join(dist, 'hashmap.json'), 'utf8'));
  const output = dryRun ? null : resolve(values.output);
  if (!dryRun) mkdirSync(output, { recursive: true });
  for (const version of versions) {
    const plan = packagePlan(dist, files, hashes, version, current);
    if (!dryRun) writePackage(dist, output, plan, version, current, target);
    console.log(`${version}: ${plan.selected.size} build files and ${Object.keys(plan.pageHashes).length} page hashes verified${dryRun ? ' (dry run)' : ''}`);
  }
}

try {
  main();
} catch (error) {
  console.error(`package-docs: ${error.message}`);
  process.exitCode = 1;
}
