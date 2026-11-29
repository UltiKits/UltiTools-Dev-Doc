import assert from 'node:assert/strict';
import { execFileSync, spawnSync } from 'node:child_process';
import { mkdtempSync, mkdirSync, readFileSync, rmSync, writeFileSync, existsSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { after, test } from 'node:test';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { createMarkdownRenderer } from 'vitepress';
import { compileTemplate } from 'vue/compiler-sfc';

const script = fileURLToPath(new URL('./import-framework-bundle.mjs', import.meta.url));
const root = mkdtempSync(path.join(tmpdir(), 'test-framework-bundle-'));
const version = '7.1.0-SNAPSHOT';
const timestamped = '7.1.0-20261129.120501-14';
const prefix = 'META-INF/ultitools-docs/';
const errorPath = 'errors/ULTI-9999.md';
const migrationPath = 'migration/migrations.json';
const errorPage = '# ULTI-9999: Fixture error\n\n## What it means\n\nFixture meaning.\n\n## Typical causes\n\nFixture cause.\n\n## How to fix\n\nFixture fix.\n';
const migration = {
  oldQualifiedName: 'example.Old', oldSimpleName: 'Old', kind: 'class',
  replacement: 'Use New<A> | New<B>.', since: '7.0.0',
  migrationAnchor: 'migration/7.0.md#old', severity: 'removed',
};
const repos = path.join(root, 'repos');
after(() => rmSync(root, { recursive: true, force: true }));

function jar(name, entries) {
  const dir = path.join(root, name);
  mkdirSync(dir);
  for (const [file, content] of Object.entries(entries)) {
    const dest = path.join(dir, file);
    mkdirSync(path.dirname(dest), { recursive: true });
    writeFileSync(dest, content);
  }
  const file = path.join(root, `${name}.jar`);
  execFileSync('zip', ['-q', file, ...Object.keys(entries)], { cwd: dir });
  return readFileSync(file);
}

function bundle({ frameworkVersion = version, formatVersion = 1,
  files = ['index.json', errorPath, migrationPath], migrationFormat = 1 } = {}) {
  return {
    [`${prefix}index.json`]: JSON.stringify({ frameworkVersion, formatVersion, files }),
    [`${prefix}${errorPath}`]: errorPage,
    [`${prefix}${migrationPath}`]: JSON.stringify({ formatVersion: migrationFormat, migrations: [migration] }),
    [`${prefix}errors/ULTI-9998.md`]: '# ULTI-9998: Not in index\n',
  };
}

function run(name, inputVersion, args = [inputVersion, path.join(root, `out-${name}`)]) {
  const base = pathToFileURL(path.join(repos, name)).href;
  const result = spawnSync(process.execPath, [script, ...args], {
    encoding: 'utf8',
    env: { ...process.env, FRAMEWORK_BUNDLE_RELEASE_REPO: base, FRAMEWORK_BUNDLE_SNAPSHOT_REPO: base },
  });
  return { code: result.status, stdout: result.stdout, stderr: result.stderr };
}

function serve(name, artifact, v = '7.0.0') {
  const snapshot = v === version;
  const artifactDir = path.join(repos, name, 'com/ultikits/UltiTools-API', v);
  mkdirSync(artifactDir, { recursive: true });
  if (snapshot) {
    writeFileSync(path.join(artifactDir, 'maven-metadata.xml'), `<metadata><versioning><snapshotVersions>
      <snapshotVersion><extension>jar</extension><classifier>sources</classifier><value>wrong</value></snapshotVersion>
      <snapshotVersion><extension>jar</extension><value>${timestamped}</value></snapshotVersion>
    </snapshotVersions></versioning></metadata>`);
  }
  writeFileSync(path.join(artifactDir, `UltiTools-API-${snapshot ? timestamped : v}.jar`), artifact);
}

function generated(name, file) {
  return readFileSync(path.join(root, `out-${name}`, '.framework-bundle', `${file}.inc`), 'utf8');
}

function rejected(runResult, name, message) {
  assert.equal(runResult.code, 1, runResult.stderr);
  assert.match(runResult.stderr, /^import-framework-bundle: /m);
  assert.match(runResult.stderr, message);
  assert.ok(!existsSync(path.join(root, `out-${name}`)));
}

test('imports only indexed error pages and migration data from the timestamped main SNAPSHOT JAR', () => {
  serve('snapshot', jar('snapshot', bundle()), version);
  const result = run('snapshot', version);
  assert.equal(result.code, 0, result.stderr);
  for (const locale of ['en', 'zh']) {
    const errors = generated('snapshot', `errors.${locale}`);
    assert.match(errors, /^## ULTI-9999: Fixture error \{#ulti-9999\}$/m);
    assert.match(errors, /^### How to fix\n\nFixture fix\./m);
    assert.doesNotMatch(errors, /ULTI-9998/);
    const table = generated('snapshot', `migration.${locale}`);
    assert.match(table, /example\.Old.*class.*removed.*Use New.*7\.0\.0/);
    assert.doesNotMatch(table, /migration\/7\.0/);
    assert.equal(table.split('\n')[2].split('|').length, 7, 'replacement must not add a column');
  }
  assert.match(result.stdout, /1 error code\(s\), 1 migration row\(s\)/);
});

test('renders literal angle brackets in error prose and table cells without changing Markdown code', async () => {
  const entries = bundle();
  entries[`${prefix}${errorPath}`] = errorPage.replace('Fixture error', 'Fixture <T>')
    .replace('Fixture fix.', 'Move the <target> placeholder. Use Set<UUID> and `Set<T>`. Escaped \\<T\\>.\n\n```text\nList<T>\n```');
  entries[`${prefix}${migrationPath}`] = JSON.stringify({
    formatVersion: 1, migrations: [{ ...migration, replacement: 'Use List<String>.' }],
  });
  serve('angles', jar('angles', entries), version);
  const result = run('angles', version);
  assert.equal(result.code, 0, result.stderr);
  const md = await createMarkdownRenderer(root);
  for (const locale of ['en', 'zh']) {
    const errors = generated('angles', `errors.${locale}`);
    const table = generated('angles', `migration.${locale}`);
    const html = md.render(`${errors}\n${table}`, { path: path.join(root, 'reference.md') });
    const { errors: templateErrors } = compileTemplate({ source: html, filename: 'reference.vue', id: 'reference' });
    assert.deepEqual(templateErrors.map(String), []);
    assert.match(html, /Fixture &lt;T&gt;/);
    assert.match(html, /Move the &lt;target&gt; placeholder\. Use Set&lt;UUID&gt;/);
    assert.match(html, /<code>Set&lt;T&gt;<\/code>/);
    assert.match(html, /Escaped &lt;T&gt;\./);
    assert.match(html, /<td>Use List&lt;String&gt;\.<\/td>/);
    assert.match(errors, /`Set<T>`/);
    assert.match(errors, /```text\nList<T>\n```/);
    assert.match(table, /Use List&lt;String&gt;\./);
  }
});

test('warns about indexed Markdown files with invalid error-code names', () => {
  const invalid = ['errors/ULTI-12345.md', 'errors/ulti-1000.md'];
  const entries = bundle({ files: ['index.json', errorPath, migrationPath, ...invalid] });
  for (const file of invalid) entries[`${prefix}${file}`] = 'Not an error-code page.\n';
  serve('bad-error-names', jar('bad-error-names', entries), version);
  const result = run('bad-error-names', version);
  assert.equal(result.code, 0, result.stderr);
  assert.match(result.stderr, /warning/i);
  for (const file of invalid) assert.ok(result.stderr.includes(file), `warning missing for ${file}`);
  assert.match(result.stdout, /1 error code\(s\)/);
});

test('uses bilingual placeholders for a 7.0.0 JAR without any bundle entries', () => {
  serve('old', jar('old', { 'META-INF/MANIFEST.MF': 'Manifest-Version: 1.0\n' }));
  const result = run('old', '7.0.0');
  assert.equal(result.code, 0, result.stderr);
  assert.match(generated('old', 'errors.en'), /ships no error-code reference.*7\.1\.0/);
  assert.match(generated('old', 'errors.zh'), /未附带错误码参考.*7\.1\.0/);
  assert.match(generated('old', 'migration.en'), /ships no migration table/);
  assert.match(generated('old', 'migration.zh'), /未附带迁移对照表/);
});

for (const inputVersion of [version, '7.1.0', '7.10.0', '8.0.0']) {
  test(`fails when the ${inputVersion} JAR has no documentation bundle`, () => {
    const name = `no-bundle-${inputVersion}`;
    serve(name, jar(name, { 'META-INF/MANIFEST.MF': 'Manifest-Version: 1.0\n' }), inputVersion);
    const result = run(name, inputVersion);
    rejected(result, name, /JAR has no META-INF\/ultitools-docs\/ bundle/);
    assert.ok(result.stderr.includes(inputVersion));
  });
}

test('fails a missing download instead of writing a placeholder', () => {
  rejected(run('missing', '7.0.0'), 'missing', /download.*(curl|couldn.t open)/i);
});

test('fails an unsupported bundle index format', () => {
  serve('index-v2', jar('index-v2', bundle({ formatVersion: 2 })), version);
  rejected(run('index-v2', version), 'index-v2', /index\.json.*formatVersion.*2/);
});

test('fails an unsupported migration table format', () => {
  serve('migration-v2', jar('migration-v2', bundle({ migrationFormat: 2 })), version);
  rejected(run('migration-v2', version), 'migration-v2', /migrations\.json.*formatVersion.*2/);
});

test('rejects unsafe index paths before reading archive entries', () => {
  for (const [i, unsafe] of ['../bad.md', '/bad.md', 'errors\\bad.md', 'errors/*.md'].entries()) {
    const name = `unsafe-${i}`;
    serve(name, jar(name, bundle({ files: ['index.json', errorPath, migrationPath, unsafe] })), version);
    rejected(run(name, version), name, /unsafe path/);
  }
});

test('rejects an incomplete or invalid archive rather than treating it as a legacy release', () => {
  serve('partial', jar('partial', { [`${prefix}${errorPath}`]: errorPage }));
  rejected(run('partial', '7.0.0'), 'partial', /missing index\.json/);
  serve('corrupt', 'not a ZIP archive');
  rejected(run('corrupt', '7.0.0'), 'corrupt', /JAR listing/);
  serve('missing-member', jar('missing-member', bundle({ files: ['index.json', errorPath, migrationPath, 'README.md'] })), version);
  rejected(run('missing-member', version), 'missing-member', /missing indexed file.*README\.md/);
});

test('freezes fragment text into a future release archive without copying generated files', () => {
  serve('freeze', jar('freeze', bundle({ frameworkVersion: '7.0.0' })));
  const tree = path.join(root, 'archive-tree');
  const en = path.join(tree, 'guide/reference/errors.md');
  const zh = path.join(tree, 'zh/guide/reference/errors.md');
  for (const [page, up, locale] of [[en, '../../', 'en'], [zh, '../../../', 'zh']]) {
    mkdirSync(path.dirname(page), { recursive: true });
    writeFileSync(page, `# Error Codes\n\n<!-- @include: ${up}.framework-bundle/errors.${locale}.inc -->\n`);
  }
  const result = run('freeze', '7.0.0', ['7.0.0', tree, '--freeze']);
  assert.equal(result.code, 0, result.stderr);
  for (const page of [en, zh]) {
    assert.match(readFileSync(page, 'utf8'), /\{#ulti-9999\}/);
    assert.doesNotMatch(readFileSync(page, 'utf8'), /@include/);
  }
  assert.ok(!existsSync(path.join(tree, '.framework-bundle')));
});
