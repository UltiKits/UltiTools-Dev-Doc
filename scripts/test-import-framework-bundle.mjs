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
  return runNode(name, [script, ...args]);
}

function runInjected(name, repo, strict, { cwd, env, cache } = {}) {
  const entry = `
    import { importFrameworkBundle } from ${JSON.stringify(pathToFileURL(script).href)};
    const state = importFrameworkBundle(process.argv[1], process.argv[2], { injectedSnapshot: true, cache: ${JSON.stringify(cache === true)} });
    console.log('bundle-state=' + state);
  `;
  return runNode(repo, ['--input-type=module', '-e', entry, version, path.join(root, `out-${name}`)], strict, { cwd, env });
}

function runNode(repo, args, strict, { cwd, env: extraEnv } = {}) {
  const base = pathToFileURL(path.join(repos, repo)).href;
  const env = { ...process.env, FRAMEWORK_BUNDLE_RELEASE_REPO: base, FRAMEWORK_BUNDLE_SNAPSHOT_REPO: base, ...extraEnv };
  delete env.FRAMEWORK_BUNDLE_STRICT;
  if (strict !== undefined) env.FRAMEWORK_BUNDLE_STRICT = strict;
  const result = spawnSync(process.execPath, args, { encoding: 'utf8', env, cwd });
  return { code: result.status, stdout: result.stdout, stderr: result.stderr };
}

function serve(name, artifact, v = '7.0.0', build = timestamped) {
  const snapshot = v === version;
  const artifactDir = path.join(repos, name, 'com/ultikits/UltiTools-API', v);
  mkdirSync(artifactDir, { recursive: true });
  if (snapshot) {
    writeFileSync(path.join(artifactDir, 'maven-metadata.xml'), `<metadata><versioning><snapshotVersions>
      <snapshotVersion><extension>jar</extension><classifier>sources</classifier><value>wrong</value></snapshotVersion>
      <snapshotVersion><extension>jar</extension><value>${build}</value></snapshotVersion>
    </snapshotVersions></versioning></metadata>`);
  }
  const file = path.join(artifactDir, `UltiTools-API-${snapshot ? build : v}.jar`);
  writeFileSync(file, artifact);
  return file;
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

test('reuses the release JAR for repeated --current runs without downloading again', () => {
  const cwd = path.join(root, 'release-workspace');
  mkdirSync(path.join(cwd, '.vitepress'), { recursive: true });
  writeFileSync(path.join(cwd, '.vitepress/config.mts'), "current: 'v7.6.0'\n");
  const file = serve('cached-release', jar('cached-release', bundle({ frameworkVersion: '7.6.0' })), '7.6.0');
  const first = runNode('cached-release', [script, '--current'], undefined, { cwd });
  assert.equal(first.code, 0, first.stderr);
  rmSync(file);
  const second = runNode('cached-release', [script, '--current'], undefined, { cwd });
  assert.equal(second.code, 0, second.stderr);
  assert.match(readFileSync(path.join(cwd, 'docs/src/.framework-bundle/errors.en.inc'), 'utf8'), /Fixture error/);
});

test('reuses a SNAPSHOT only while metadata identifies the same timestamped JAR', () => {
  const cwd = path.join(root, 'snapshot-workspace');
  mkdirSync(cwd);
  const file = serve('cached-snapshot', jar('cached-snapshot', bundle()), version);
  const options = { cwd, cache: true };
  const first = runInjected('cached-snapshot-first', 'cached-snapshot', '1', options);
  assert.equal(first.code, 0, first.stderr);
  rmSync(file);
  const second = runInjected('cached-snapshot-second', 'cached-snapshot', '1', options);
  assert.equal(second.code, 0, second.stderr);
  const entries = bundle();
  entries[`${prefix}${errorPath}`] = errorPage.replace('Fixture error', 'New build');
  serve('cached-snapshot', jar('cached-snapshot-new', entries), version, '7.1.0-20261129.120501-15');
  const third = runInjected('cached-snapshot-third', 'cached-snapshot', '1', options);
  assert.equal(third.code, 0, third.stderr);
  assert.match(generated('cached-snapshot-third', 'errors.en'), /New build/);
});

test('rewrites only real headings and leaves fenced and indented code untouched', () => {
  const name = 'code-headings';
  const entries = bundle();
  entries[`${prefix}${errorPath}`] = errorPage.replace('Fixture error', 'Fixture `List<T>` error')
    + "\n### Duplicate JARs\n\nRemove the duplicate.\n"
    + '\n```markdown\n## Literal heading\n```\n\n    ## Indented literal\n';
  serve(name, jar(name, entries), version);
  const result = run(name, version);
  assert.equal(result.code, 0, result.stderr);
  const errors = generated(name, 'errors.en');
  assert.match(errors, /^## ULTI-9999: Fixture `List<T>` error \{#ulti-9999\}$/m);
  assert.match(errors, /^#### Duplicate JARs$/m);
  assert.match(errors, /^### What it means$/m);
  assert.match(errors, /```markdown\n## Literal heading\n```\n\n    ## Indented literal/);
});

test('accepts rows without the unused bundle-relative migrationAnchor', () => {
  const name = 'migration-without-anchor';
  const entries = bundle();
  const { migrationAnchor, ...plainRow } = migration;
  entries[`${prefix}${migrationPath}`] = JSON.stringify({ formatVersion: 1, migrations: [plainRow] });
  serve(name, jar(name, entries), version);
  const result = run(name, version);
  assert.equal(result.code, 0, result.stderr);
  assert.match(generated(name, 'migration.en'), /example\.Old/);
});

for (const [kind, markup] of [['container', '::: warning\nDirective\n:::'], ['template', '{{ unsafe }}']]) {
  test(`rejects ${kind} markup in bundle prose`, () => {
    const name = `unexpected-${kind}`;
    const entries = bundle();
    entries[`${prefix}${errorPath}`] = `${errorPage}\n${markup}\n`;
    serve(name, jar(name, entries), version);
    rejected(run(name, version), name, /unexpected VitePress directive or template markup/);
  });
}

for (const command of ['curl', 'unzip']) {
  test(`missing ${command} is fatal even for a lenient SNAPSHOT build`, () => {
    const bin = path.join(root, `bin-without-${command}`);
    mkdirSync(bin);
    const otherCommand = command === 'curl' ? 'unzip' : 'curl';
    const real = execFileSync('which', [otherCommand], { encoding: 'utf8' }).trim();
    writeFileSync(path.join(bin, otherCommand), `#!/bin/sh\nexec ${JSON.stringify(real)} "$@"\n`, { mode: 0o755 });
    const name = `missing-${command}`;
    serve(name, jar(name, bundle()), version);
    const result = runInjected(name, name, '0', { env: { PATH: bin } });
    assert.equal(result.code, 1, result.stderr);
    assert.match(result.stderr, new RegExp(`missing required tool: ${command}`));
    assert.doesNotMatch(result.stderr, /::warning::/);
    assert.ok(!existsSync(path.join(root, `out-${name}`)));
  });
}

test('curl retries wait at least a minute and stay within the process timeout', async () => {
  const bin = path.join(root, 'bin-curl-budget');
  const log = path.join(root, 'curl-budget.log');
  mkdirSync(bin);
  writeFileSync(path.join(bin, 'curl'), '#!/bin/sh\nprintf "%s\\n" "$@" > "$CURL_LOG"\nexit 22\n', { mode: 0o755 });
  const result = runInjected('curl-budget', 'curl-budget', '1', { env: { PATH: bin, CURL_LOG: log } });
  assert.equal(result.code, 1);
  const args = readFileSync(log, 'utf8').split('\n');
  const option = (name) => Number(args[args.indexOf(name) + 1]);
  // Without --retry-delay curl backs off 1, 2, 4, ... seconds and honours Retry-After.
  assert.ok(!args.includes('--retry-delay') && !args.includes('--retry-all-errors'), args.join(' '));
  const waits = Array.from({ length: option('--retry') }, (_, i) => 2 ** i);
  assert.ok(waits.reduce((sum, wait) => sum + wait, 0) >= 60, args.join(' '));
  assert.ok(option('--retry-max-time') >= 60, args.join(' '));
  const { downloadTimeoutMs } = await import(pathToFileURL(script).href);
  // Worst case: the last backoff starts just inside --retry-max-time, then one full attempt.
  const worst = option('--retry-max-time') + waits.at(-1) + option('--max-time');
  assert.ok(worst * 1000 < downloadTimeoutMs, `${worst}s against ${downloadTimeoutMs}ms`);
});

for (const [name, entries, message] of [
  ['no-bundle', { 'README.md': 'no docs' }, /JAR has no .* bundle/],
  ['unknown-format', bundle({ formatVersion: 2 }), /unsupported formatVersion 2/],
  ['malformed-content', { ...bundle(), [`${prefix}${errorPath}`]: '# Incorrect title' }, /expected the error-code title/],
]) {
  test(`strict SNAPSHOT rejects ${name} without writing fallback output`, () => {
    const fixture = `strict-${name}`;
    serve(fixture, jar(fixture, entries), version);
    const result = runInjected(fixture, fixture, '1');
    assert.equal(result.code, 1, result.stderr);
    assert.match(result.stderr, message);
    assert.doesNotMatch(result.stderr, /::warning::/);
    assert.ok(!existsSync(path.join(root, `out-${fixture}`)));
  });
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

for (const [name, entries, cause] of [
  ['missing', null, /curl download .* failed/],
  ['no-bundle', { 'META-INF/MANIFEST.MF': 'Manifest-Version: 1.0\n' }, /JAR has no META-INF\/ultitools-docs\/ bundle/],
  ['index-v2', bundle({ formatVersion: 2 }), /index\.json: unsupported formatVersion 2/],
  ['malformed', { ...bundle(), [`${prefix}${migrationPath}`]: '{' }, /migration\/migrations\.json:/],
]) {
  test(`snapshot injection warns and writes four bilingual placeholders for ${name}`, () => {
    const fixture = `injected-${name}`;
    if (entries) serve(fixture, jar(fixture, entries), version);
    const result = runInjected(fixture, fixture);
    assert.equal(result.code, 0, result.stderr);
    assert.match(result.stderr, /^::warning::.*7\.1\.0-SNAPSHOT.*temporarily unavailable/im);
    assert.match(result.stderr, /^=== WARNING: SNAPSHOT FRAMEWORK BUNDLE PLACEHOLDERS ===\n/m);
    assert.match(result.stderr, cause);
    assert.match(result.stdout, /^bundle-state=placeholder$/m);
    for (const type of ['errors', 'migration']) {
      assert.match(generated(fixture, `${type}.en`), /temporarily unavailable for this pre-release/);
      assert.match(generated(fixture, `${type}.zh`), /此预发行版本.*暂不可用/);
    }
  });
}

for (const [index, strict] of ['1', 'true', 'TRUE', ' 1 ', '\t TrUe \n'].entries()) {
  test(`snapshot injection is strict for FRAMEWORK_BUNDLE_STRICT=${JSON.stringify(strict)}`, () => {
    const name = `strict-missing-${index}`;
    const result = runInjected(name, 'injected-missing', strict);
    assert.equal(result.code, 1, result.stderr);
    assert.match(result.stderr, /curl download .* failed/);
    assert.doesNotMatch(result.stderr, /::warning::/);
    assert.ok(!existsSync(path.join(root, `out-${name}`)));
  });
}

for (const [index, strict] of ['', ' \t ', '0', ' 0 ', 'false', ' FaLsE '].entries()) {
  test(`snapshot injection is lenient for FRAMEWORK_BUNDLE_STRICT=${JSON.stringify(strict)}`, () => {
    const name = `lenient-missing-${index}`;
    const result = runInjected(name, 'injected-missing', strict);
    assert.equal(result.code, 0, result.stderr);
    assert.match(generated(name, 'errors.en'), /temporarily unavailable for this pre-release/);
  });
}

test('snapshot injection rejects an unknown strict flag even with a valid bundle available', () => {
  const name = 'invalid-strict-flag';
  serve(name, jar(name, bundle()), version);
  const result = runInjected(name, name, 'yes');
  assert.equal(result.code, 1, result.stderr);
  assert.match(result.stderr, /FRAMEWORK_BUNDLE_STRICT must be 1\/true or 0\/false/);
  assert.doesNotMatch(result.stderr, /::warning::/);
  assert.ok(!existsSync(path.join(root, `out-${name}`)));
});

test('snapshot injection writes real reference fragments when the bundle is available', () => {
  const name = 'injected-valid';
  serve(name, jar(name, bundle()), version);
  const result = runInjected(name, name);
  assert.equal(result.code, 0, result.stderr);
  assert.equal(result.stderr, '');
  assert.match(result.stdout, /^bundle-state=real$/m);
  for (const locale of ['en', 'zh']) {
    assert.match(generated(name, `errors.${locale}`), /ULTI-9999: Fixture error/);
    assert.match(generated(name, `migration.${locale}`), /example\.Old.*removed.*Use New/);
  }
});

test('snapshot injection still fails if it cannot write the output fragments', () => {
  const name = 'injected-write-failure';
  serve(name, jar(name, bundle()), version);
  writeFileSync(path.join(root, `out-${name}`), 'not a directory');
  const result = runInjected(name, name);
  assert.equal(result.code, 1, result.stderr);
  assert.match(result.stderr, /ENOTDIR/);
  assert.doesNotMatch(result.stderr, /::warning::/);
});

const alphaSha = 'a'.repeat(40);
const frameworkSha = 'b'.repeat(40);
const deployed = { commit: alphaSha, frameworkCommit: frameworkSha, frameworkBundle: 'real' };
for (const [name, body, force, trigger] of [
  ['unchanged real bundle', deployed, '', false],
  ['unchanged placeholders', { ...deployed, frameworkBundle: 'placeholder' }, '', true],
  ['legacy status without bundle state', { ...deployed, frameworkBundle: undefined }, '', true],
  ['unrecognized bundle state', { ...deployed, frameworkBundle: 'unknown' }, '', true],
  ['changed alpha commit', { ...deployed, commit: 'c'.repeat(40) }, '', true],
  ['changed framework commit', { ...deployed, frameworkCommit: 'd'.repeat(40) }, '', true],
  ['missing framework commit', { ...deployed, frameworkCommit: undefined }, '', true],
  ['missing status', '', '', true],
  ['malformed status', `${JSON.stringify(deployed)}\ninvalid`, '', true],
  ['manual force with an unchanged real bundle', deployed, 'true', true],
]) {
  test(`nightly rebuild decision: ${name}`, () => {
    const decide = fileURLToPath(new URL('./decide-snapshot-rebuild.mjs', import.meta.url));
    const result = spawnSync(process.execPath, [decide], {
      encoding: 'utf8',
      input: typeof body === 'string' ? body : JSON.stringify(body),
      env: { ...process.env, ALPHA_SHA: alphaSha, FRAMEWORK_SHA: frameworkSha, FORCE_INPUT: force },
    });
    assert.equal(result.status, 0, result.stderr);
    assert.equal(result.stdout, `trigger=${trigger}\n`);
  });
}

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
