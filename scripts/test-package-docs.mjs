import assert from 'node:assert/strict';
import { spawnSync, execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, readdirSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import test from 'node:test';

const packer = fileURLToPath(new URL('./package-docs.mjs', import.meta.url));
const current = 'v7.7.0';
const archive = 'v6.5.0';
const target = '1'.repeat(40);
const digest = (data) => createHash('sha256').update(data).digest('hex');

function fixture(context) {
  const root = mkdtempSync(join(tmpdir(), 'docs-package-'));
  context.after(() => rmSync(root, { recursive: true, force: true }));
  const dist = join(root, '.vitepress/dist');
  const output = join(root, 'packages');
  const write = (path, content) => {
    mkdirSync(dirname(path), { recursive: true });
    writeFileSync(path, content);
  };
  const versions = (list) => write(join(root, 'scripts/released-doc-versions.json'), JSON.stringify(list));
  const pages = ['index', 'zh/index', `${archive}/index`, `zh/${archive}/index`, 'v7.8.0-SNAPSHOT/index'];
  const hashes = Object.fromEntries(pages.map((page, index) => [`${page.replaceAll('/', '_')}.md`, `hash${index}`]));

  write(join(root, '.vitepress/config.mts'), `const versions = {\n  versionsConfig: {\n    current: '${current}',\n  },\n};\n`);
  versions([archive, current]);
  write(join(dist, 'hashmap.json'), JSON.stringify(hashes));
  for (const [index, page] of pages.entries()) {
    const key = `${page.replaceAll('/', '_')}.md`;
    const chunk = `assets/${key}.${hashes[key]}`;
    write(join(dist, `${page}.html`), `<script src="/assets/app.apphash.js"></script><link href="/${chunk}.lean.js"><link href="/assets/style.hash.css">`);
    write(join(dist, `${page}.md`), `Rendered Markdown with inline example ${index}\n`);
    write(join(dist, `${chunk}.js`), 'export const page = true;');
    write(join(dist, `${chunk}.lean.js`), 'export const lean = true;');
  }
  for (const file of ['app.apphash.js', 'style.hash.css', 'font.woff2', 'chunks/SearchIndex.hash.js']) {
    write(join(dist, 'assets', file), file);
  }
  write(join(dist, 'favicon.ico'), 'icon');
  write(join(dist, '_headers'), 'site-only headers');
  write(join(dist, '_redirects'), 'site-only redirects');
  write(join(dist, 'sitemap.xml'), 'site-wide sitemap');
  for (const locale of ['', 'zh/']) {
    write(join(dist, '_llms', locale, 'v6.2.4', 'llms-full.txt'), 'restored retired documentation');
    for (const version of [archive, current]) {
      for (const file of ['llms.txt', 'llms-full.txt']) {
        write(join(dist, locale, version, file), `${locale}${version}/${file}\n`);
      }
    }
  }
  const run = (...args) => spawnSync(process.execPath, [packer, ...args], { cwd: root, encoding: 'utf8' });
  return { dist, output, versions, run };
}

test('dry run verifies the current package and fails on a missing navigation chunk', (context) => {
  const { dist, output, run } = fixture(context);
  const healthy = run('--dry-run');
  assert.equal(healthy.status, 0, healthy.stderr);
  assert.equal(existsSync(output), false);
  rmSync(join(dist, 'assets/zh_index.md.hash1.js'));
  const broken = run('--dry-run');
  assert.equal(broken.status, 1, broken.stderr);
  assert.match(broken.stderr, /missing page chunk.*zh_index\.md\.hash1\.js/i);
});

test('dry run fails when a page references a missing shared asset', (context) => {
  const { dist, run } = fixture(context);
  rmSync(join(dist, 'assets/style.hash.css'));
  const broken = run('--dry-run');
  assert.equal(broken.status, 1, broken.stderr);
  assert.match(broken.stderr, /index\.html.*assets\/style\.hash\.css/);
});

test('the release-list guard rejects a missing current version before building', (context) => {
  const { dist, versions, run } = fixture(context);
  rmSync(dist, { recursive: true });
  const healthy = run('--check-list');
  assert.equal(healthy.status, 0, healthy.stderr);
  assert.equal(healthy.stdout.trim(), current);
  versions([archive]);
  const broken = run('--check-list');
  assert.equal(broken.status, 1, broken.stderr);
  assert.match(broken.stderr, /v7\.7\.0.*released-doc-versions\.json/);
  assert.match(run('--check-list', '--versions', archive).stderr, /v7\.7\.0.*released-doc-versions\.json/);
  versions([archive, current]);
  const unlisted = run('--check-list', '--versions', 'v7.8.0');
  assert.equal(unlisted.status, 1, unlisted.stderr);
  assert.match(unlisted.stderr, /v7\.8\.0.*released-doc-versions\.json/);
});

test('one build produces isolated current and archive packages, manifests and six release files', (context) => {
  const { output, run } = fixture(context);
  const result = run('--versions', `${current},${archive}`, '--output', output, '--source', target);
  assert.equal(result.status, 0, result.stderr);
  for (const [version, latest] of [[current, true], [archive, false]]) {
    const directory = join(output, version);
    const name = `ultitools-docs-${version}`;
    const zip = `${name}.zip`;
    const archivePath = join(directory, zip);
    const entries = execFileSync('unzip', ['-Z1', archivePath], { encoding: 'utf8' }).trim().split('\n');
    const members = entries.filter((entry) => !entry.endsWith('/'));
    const paths = members.map((entry) => entry.slice(name.length + 1));
    const read = (entry) => execFileSync('unzip', ['-p', archivePath, `${name}/${entry}`]);
    const pageRoot = latest ? '' : `${archive}/`;
    assert.ok(members.every((entry) => entry.startsWith(`${name}/`)));
    assert.ok(paths.includes(`site/${pageRoot}index.html`));
    assert.ok(paths.includes(`site/zh/${pageRoot}index.html`));
    assert.ok(paths.includes(`site/${pageRoot}index.md`));
    assert.ok(paths.includes('site/assets/chunks/SearchIndex.hash.js'));
    assert.ok(paths.includes('site/favicon.ico'));
    assert.ok(!paths.some((path) => /_headers|_redirects|sitemap\.xml|SNAPSHOT/.test(path)));
    assert.deepEqual(paths.filter((path) => path.startsWith('site/_llms/')), [], `${version} contains retired llms files`);
    assert.ok(!paths.includes(latest ? `site/${archive}/index.html` : 'site/zh/index.html'));
    assert.ok(!paths.includes(latest ? `site/assets/${archive}_index.md.hash2.js` : 'site/assets/index.md.hash0.js'));
    if (!latest) assert.match(read('site/index.html').toString(), /url=\/v6\.5\.0\//);
    assert.deepEqual(Object.keys(JSON.parse(read('site/hashmap.json'))), latest ? ['index.md', 'zh_index.md'] : [`${archive}_index.md`, `zh_${archive}_index.md`]);
    const manifest = JSON.parse(read('MANIFEST.json'));
    assert.deepEqual(Object.keys(manifest.files).sort(), paths.filter((entry) => entry !== 'MANIFEST.json').sort());
    for (const [entry, hash] of Object.entries(manifest.files)) assert.equal(hash, digest(read(entry)), entry);
    assert.match(read('README.md').toString(), /python3 -m http\.server -d site 8080/);
    assert.match(read('README.md').toString(), new RegExp(target));
    const outputFiles = [zip, 'llms.en.txt', 'llms-full.en.txt', 'llms.zh.txt', 'llms-full.zh.txt'];
    assert.deepEqual(readdirSync(directory).sort(), [...outputFiles, 'SHA256SUMS', 'release.json'].sort());
    assert.deepEqual(JSON.parse(readFileSync(join(directory, 'release.json'))), { version, target, latest });
    for (const locale of ['en', 'zh']) {
      for (const kind of ['llms', 'llms-full']) {
        assert.equal(readFileSync(join(directory, `${kind}.${locale}.txt`), 'utf8'), `${locale === 'zh' ? 'zh/' : ''}${version}/${kind}.txt\n`);
      }
    }
    const sums = readFileSync(join(directory, 'SHA256SUMS'), 'utf8');
    assert.equal(sums, outputFiles.map((file) => `${digest(readFileSync(join(directory, file)))}  ${file}\n`).join(''));
  }
});
