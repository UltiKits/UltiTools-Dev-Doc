import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { runInNewContext } from 'node:vm';
import test from 'node:test';

const legacy = JSON.parse(readFileSync(new URL('./legacy-doc-pages.json', import.meta.url)));
const archived = Object.keys(legacy);
const locales = ['', '/zh'];
const bundles = ['llms.txt', 'llms-full.txt'];
const manual = '/javadoc /api/ 301\n/en/* /:splat 301\n/v6.1.0/zh/* /zh/v6.1.0/:splat 301\n';

function run(root, script, nodeArgs = [], scriptArgs = []) {
  const file = fileURLToPath(new URL(`./${script}.mjs`, import.meta.url));
  return spawnSync(process.execPath, [...nodeArgs, file, ...scriptArgs], { cwd: root, encoding: 'utf8' });
}

function fixture(context, { current = 'v7.7.0', kept = ['v6.5.0'], extra = [], publicRules = manual } = {}) {
  const root = mkdtempSync(join(tmpdir(), 'release-redirects-'));
  context.after(() => rmSync(root, { recursive: true, force: true }));
  const dist = join(root, '.vitepress/dist');
  const write = (file, text = '') => {
    mkdirSync(dirname(file), { recursive: true });
    writeFileSync(file, text);
  };
  const releases = [...new Set([...archived, ...kept, 'v7.7.0', current, ...extra])];
  const asset = (route, text) => write(join(dist, route), text);
  write(join(root, '.vitepress/config.mts'), `versionsConfig: {\n  current: '${current}'\n}\n`);
  write(join(root, 'scripts/released-doc-versions.json'), JSON.stringify(releases));
  write(join(root, 'scripts/legacy-doc-pages.json'), JSON.stringify(legacy));
  write(join(root, 'docs/public/_redirects'), publicRules);
  write(join(root, 'functions/api/index.js'));
  write(join(root, 'functions/api/[[path]].js'));
  asset('/_redirects', publicRules);
  for (const version of kept) mkdirSync(join(root, 'docs/archive', version), { recursive: true });
  for (const version of [current, ...kept]) {
    for (const locale of locales) {
      const pages = version === current ? locale : `${locale}/${version}`;
      asset(`${pages}/index.html`);
      asset(`${pages || '/index'}.md`);
      for (const name of bundles) asset(`${locale}/${version}/${name}`);
      const keys = new Set(archived.filter((entry) => entry.startsWith(version.startsWith('v6.') ? 'v6.' : 'v7.'))
        .flatMap((entry) => legacy[entry]));
      for (const key of keys) {
        if (key.startsWith('zh/') !== Boolean(locale)) continue;
        const page = locale ? key.slice(3) : key;
        if (['index', 'guide/quick-start'].includes(page)) continue;
        for (const extension of ['.html', '.md']) asset(`${pages}/${page}${extension}`);
      }
    }
  }
  return { root, dist, asset, releases, kept, current };
}

function readRules(dist) {
  return readFileSync(join(dist, '_redirects'), 'utf8').split('\n')
    .filter((line) => line.startsWith('/')).map((line) => line.split(/\s+/));
}

function firstRule(rules, url) {
  return rules.find(([source]) => source.endsWith('/*')
    ? url.startsWith(source.slice(0, -1)) : url === source);
}

function resolve(rules, url) {
  for (let hops = 0; hops < 4; hops++) {
    const rule = firstRule(rules, url);
    if (!rule) return url;
    const [source, target, status] = rule;
    url = source.endsWith('/*') ? target.replace(':splat', url.slice(source.length - 1)) : target;
    if (status === '200') return url;
  }
  assert.fail(`redirect chain did not terminate at ${url}`);
}

function hasAsset(dist, route) {
  const file = route.endsWith('/') ? `${route}index.html` : /\.(?:html|md|txt)$/.test(route) ? route : `${route}.html`;
  return existsSync(join(dist, file));
}

function installMockBundles({ asset, kept, current, releases }) {
  for (const version of releases.filter((entry) => entry !== current && !kept.includes(entry))) {
    for (const locale of locales) {
      for (const name of bundles) asset(`${archived.includes(version) ? '/_llms' : ''}${locale}/${version}/${name}`);
    }
  }
}

test('generated rules resolve all 1,301 legacy keys with extensionless, HTML and Markdown requests', (context) => {
  const { root, dist, ...data } = fixture(context);
  installMockBundles(data);
  const result = run(root, 'generate-redirects');
  assert.equal(result.status, 0, result.stderr);
  const rules = readRules(dist);
  assert.equal(archived.length, 18);
  assert.equal(Object.values(legacy).flat().length, 1301);
  for (const [version, keys] of Object.entries(legacy)) {
    for (const key of keys) {
      const locale = key.startsWith('zh/') ? '/zh' : '';
      const page = locale ? key.slice(3) : key;
      const prefix = `${locale}/${version}`;
      const target = version.startsWith('v6.') ? `${locale}/v6.5.0` : locale;
      for (const route of page === 'index'
        ? [prefix, `${prefix}/index.html`, `${prefix}/index.md`, `${prefix}.md`]
        : ['', '.html', '.md'].map((suffix) => `${prefix}/${page}${suffix}`)) {
        const resolved = resolve(rules, route);
        assert.ok(resolved !== route && hasAsset(dist, resolved), `${route} → ${resolved}`);
      }
      if (page === 'index') {
        assert.deepEqual(firstRule(rules, `${prefix}.md`), [`${prefix}.md`, `${target || '/index'}.md`, '301']);
        assert.equal(resolve(rules, `${prefix}/index.md`), `${target || '/index'}.md`);
      } else if (page === 'guide/introduction') {
        assert.equal(resolve(rules, `${prefix}/${page}`), `${target}/${page}`);
      } else if (page === 'guide/quick-start') {
        assert.equal(resolve(rules, `${prefix}/${page}`), `${target}/`);
        assert.equal(resolve(rules, `${prefix}/${page}.html`), `${target}/`);
        assert.deepEqual(firstRule(rules, `${prefix}/${page}.md`), [`${prefix}/${page}.md`, `${target || '/index'}.md`, '301']);
      }
    }
    for (const locale of locales) {
      const prefix = `${locale}/${version}`;
      for (const name of bundles) {
        const request = `${prefix}/${name}`;
        assert.deepEqual(firstRule(rules, request), [request, `/_llms${request}`, '200']);
        assert.ok(hasAsset(dist, resolve(rules, request)));
      }
    }
  }
  assert.equal(resolve(rules, '/v6.1.0/zh/guide/introduction'), '/zh/v6.5.0/guide/introduction');
  assert.equal(firstRule(rules, '/v7.7.0/guide/introduction'), undefined);
  assert.equal(run(root, 'generate-redirects').status, 0);
  assert.deepEqual(readRules(dist), rules);
});

test('v8 targets the highest retained v7 archive rather than the current release', (context) => {
  const { root, dist, ...data } = fixture(context, { current: 'v8.0.0', kept: ['v6.5.0', 'v7.8.1', 'v7.8.0'] });
  installMockBundles(data);
  const result = run(root, 'generate-redirects');
  assert.equal(result.status, 0, result.stderr);
  const rules = readRules(dist);
  assert.equal(resolve(rules, '/v7.6.0/guide/introduction'), '/v7.8.1/guide/introduction');
  assert.equal(resolve(rules, '/zh/v7.6.0.md'), '/zh/v7.8.1.md');
  assert.equal(resolve(rules, '/zh/v7.6.0/guide/quick-start.html'), '/zh/v7.8.1/');
  assert.equal(firstRule(rules, '/v7.7.0/guide/introduction'), undefined);
});

test('retired snapshot Markdown homes resolve in both locales', (context) => {
  const { root, dist, ...data } = fixture(context);
  installMockBundles(data);
  assert.equal(run(root, 'generate-redirects').status, 0);
  const rules = readRules(dist);
  for (const locale of locales) {
    for (const suffix of ['.md', '/index.md']) {
      const url = `${locale}/v7.7.0-SNAPSHOT${suffix}`;
      assert.deepEqual(firstRule(rules, url), [url, `${locale || '/index'}.md`, '301']);
    }
  }
});

test('a release jump retires the next patch snapshot unless still served', (context) => {
  const { root, dist, ...data } = fixture(context, { current: 'v7.14.0', extra: ['v7.12.2', 'v7.13.0'] });
  installMockBundles(data);
  data.asset('/v7.13.1-SNAPSHOT/index.html');
  const result = run(root, 'generate-redirects');
  assert.equal(result.status, 0, result.stderr);
  const rules = readRules(dist);
  for (const locale of locales) {
    const path = `${locale}/v7.12.3-SNAPSHOT/guide/quick-start`;
    assert.equal(firstRule(rules, `${locale}/v7.12.3-SNAPSHOT/llms.txt`), undefined);
    assert.equal(firstRule(rules, path)?.[2], '301');
    assert.equal(resolve(rules, path), `${locale}/guide/quick-start`);
    assert.equal(firstRule(rules, `${locale}/v7.13.1-SNAPSHOT/guide/quick-start`), undefined);
    assert.equal(firstRule(rules, `${locale}/v7.14.1-SNAPSHOT.md`), undefined);
  }
});

test('ten latest retired SNAPSHOT labels get all three splats, and older labels keep static rules', (context) => {
  const { root, dist, asset } = fixture(context, { kept: ['v6.5.0', ...archived], extra: ['v7.8.0'] });
  asset('/v7.8.0-SNAPSHOT/index.html');
  const result = run(root, 'generate-redirects');
  assert.equal(result.status, 0, result.stderr);
  const rules = readRules(dist);
  assert.equal(rules.filter(([source]) => /-SNAPSHOT(\/zh)?\/\*$/.test(source)).length, 30);
  for (const prefix of ['/v6.3.2-SNAPSHOT', '/zh/v6.3.2-SNAPSHOT', '/v6.3.2-SNAPSHOT/zh']) {
    assert.equal(firstRule(rules, `${prefix}/guide/introduction`), undefined);
    assert.equal(firstRule(rules, `${prefix}/llms-full.txt`)[2], '301');
  }
  assert.deepEqual(firstRule(rules, '/zh/v6.3.2-SNAPSHOT'), ['/zh/v6.3.2-SNAPSHOT', '/zh/', '301']);
  assert.equal(resolve(rules, '/v6.4.0-SNAPSHOT/guide/introduction'), '/guide/introduction');
  assert.equal(firstRule(rules, '/v7.8.0-SNAPSHOT/guide/introduction'), undefined);
  assert.equal(run(root, 'snapshot-redirect-window').status, 0);
});

test('handwritten and generated rules are stably grouped, with Markdown rewrites before any matching dynamic rule', (context) => {
  const { root, dist, asset, ...data } = fixture(context, { publicRules: [
    '/en/* /:splat 301',
    '/javadoc /api/ 301',
    '/v6.1.0/:asset /guide/:asset 301',
    '# Exact routes may overlap a * or :placeholder source.',
    '/en/guide /guide/ 301',
    '/v6.1.0/zh/* /zh/v6.1.0/:splat 301',
    '',
  ].join('\n') });
  asset('/guide/index.html');
  installMockBundles({ asset, ...data });
  const result = run(root, 'generate-redirects');
  assert.equal(result.status, 0, result.stderr);
  const rules = readRules(dist);
  const boundary = rules.findIndex(([source]) => /\*|:[A-Za-z]\w*/.test(source));
  assert.ok(boundary > 0);
  assert.ok(rules.slice(boundary).every(([source]) => /\*|:[A-Za-z]\w*/.test(source)), 'all exact rules must precede the first dynamic rule');
  assert.deepEqual(rules.slice(0, 3), [
    ['/javadoc', '/api/', '301'],
    ['/en/guide', '/guide/', '301'],
    ['/v6.1.0/llms.txt', '/_llms/v6.1.0/llms.txt', '200'],
  ]);
  assert.deepEqual(rules.slice(boundary, boundary + 4).map(([source]) => source), [
    '/en/*', '/v6.1.0/:asset', '/v6.1.0/zh/*', '/v6.1.0/*',
  ]);
  assert.deepEqual(firstRule(rules, '/en/guide'), ['/en/guide', '/guide/', '301']);
  assert.equal(resolve(rules, '/v6.1.0/zh/guide/introduction'), '/zh/v6.5.0/guide/introduction');
  const redirects = join(dist, '_redirects');
  const contents = readFileSync(redirects, 'utf8');
  const checked = run(root, 'generate-redirects', [], ['--check']);
  assert.equal(checked.status, 0, checked.stderr);
  assert.equal(run(root, 'generate-redirects').status, 0);
  assert.equal(readFileSync(redirects, 'utf8'), contents);
});

test('the artifact check rejects an exact rule after a dynamic rule below the individual limits', (context) => {
  const { root, dist, ...data } = fixture(context, { publicRules: '/start / 301\n/en/* /:splat 301\n/late / 301\n' });
  installMockBundles(data);
  const redirects = join(dist, '_redirects');
  const contents = readFileSync(redirects, 'utf8');
  const result = run(root, 'generate-redirects', [], ['--check']);
  assert.equal(result.status, 1);
  assert.match(result.stderr, /line 3: static redirect \/late follows a dynamic redirect/);
  assert.equal(readFileSync(redirects, 'utf8'), contents);
});

test('the artifact check resolves HTML, Markdown, directory indexes, Functions and static rewrites', (context) => {
  const { root, ...data } = fixture(context, { publicRules: [
    '/javadoc /api/ 301',
    '/zh/api/version-wrapper /api/version-wrapper 301',
    '/old-extensionless /v6.5.0/guide/introduction 301',
    '/old-html /v6.5.0/guide/introduction.html 301',
    '/old-directory /v6.5.0 301',
    '',
  ].join('\n') });
  installMockBundles(data);
  const generated = run(root, 'generate-redirects');
  assert.equal(generated.status, 0, generated.stderr);
  const result = run(root, 'generate-redirects', [], ['--check']);
  assert.equal(result.status, 0, result.stderr);
  assert.match(result.stdout, /static 301 targets/);
});

for (const [label, target, followup] of [
  ['nonexistent Markdown homepage', '/zh/v6.5.0/index.md'],
  ['directory without an index', '/_llms/'],
  ['missing rewritten asset', '/old-llms.txt', '/old-llms.txt /_llms/missing.txt 200'],
  ['redirect loop', '/former', '/former /old 301'],
  ['unknown API route', '/api/missing'],
]) {
  test(`the artifact check rejects ${label}`, (context) => {
    const { root, dist, asset } = fixture(context);
    mkdirSync(join(dist, '_llms'));
    asset('/_redirects', [`/old ${target} 301`, followup || ''].join('\n'));
    const result = run(root, 'generate-redirects', [], ['--check']);
    assert.equal(result.status, 1, result.stderr);
    assert.ok(result.stderr.includes(`line 1: static 301 /old → ${target}`), result.stderr);
  });
}

for (const [kind, extraRules] of [
  ['dynamic', Array.from({ length: 90 }, (_, index) => `/extra${index}/* /:splat 301`)],
  ['static', Array.from({ length: 1800 }, (_, index) => `/extra${index} / 301`)],
]) {
  test(`build rejects more ${kind} rules than the CI budget`, (context) => {
    const { root, ...data } = fixture(context, { publicRules: `${manual}${extraRules.join('\n')}\n` });
    installMockBundles(data);
    const result = run(root, 'generate-redirects');
    assert.notEqual(result.status, 0);
    assert.match(result.stderr, new RegExp(`${kind}.*(?:90|1800)`));
  });
}

test('fetches the expected assets from release links and keeps removed and never-archived paths distinct', async (context) => {
  const { root, dist } = fixture(context, { current: 'v7.8.0', kept: ['v6.5.0', ...archived.filter((entry) => entry !== 'v7.6.0')] });
  const { fetchReleasedLlms } = await import('./fetch-released-llms.mjs');
  const names = ['llms.en.txt', 'llms-full.en.txt', 'llms.zh.txt', 'llms-full.zh.txt'];
  const seen = [];
  await fetchReleasedLlms(root, { download: async (url) => {
    const match = /^https:\/\/github\.com\/UltiKits\/UltiTools-Dev-Doc\/releases\/download\/docs-(v7\.[67]\.0)\/([^/]+)$/.exec(url);
    assert.ok(match, url);
    const [, version, name] = match;
    seen.push(`${version}/${name}`);
    if (name === 'SHA256SUMS') {
      return Buffer.from(names.map((asset) => `${createHash('sha256').update(`${version}/${asset}`).digest('hex')}  ${asset}\n`).join(''));
    }
    return Buffer.from(`${version}/${name}`);
  } });
  for (const [version, prefix] of [['v7.6.0', '/_llms'], ['v7.7.0', '']]) {
    for (const locale of locales) {
      for (const name of bundles) {
        const source = name.replace('.txt', `.${locale ? 'zh' : 'en'}.txt`);
        assert.equal(readFileSync(join(dist, `${prefix}${locale}/${version}/${name}`), 'utf8'), `${version}/${source}`);
      }
    }
  }
  assert.equal(seen.length, 10);
});

test('fully retained site makes no llms downloads', async (context) => {
  const { root } = fixture(context, { kept: ['v6.5.0', ...archived] });
  const { fetchReleasedLlms } = await import('./fetch-released-llms.mjs');
  await fetchReleasedLlms(root, { download: async () => assert.fail('unexpected download') });
});

test('the build command fails on persistent download errors and checksum mismatches', (context) => {
  const { root, dist } = fixture(context, { kept: ['v6.5.0', ...archived.filter((entry) => entry !== 'v7.6.0')] });
  const fakeFetch = (response) => `data:text/javascript,${encodeURIComponent(`
    import timers from 'node:timers/promises';
    import { syncBuiltinESMExports } from 'node:module';
    timers.setTimeout = async (milliseconds) => { console.error('delay:', milliseconds); };
    syncBuiltinESMExports();
    globalThis.fetch = async (url) => { ${response} };
  `)}`;
  const unavailable = run(root, 'fetch-released-llms', ['--import', fakeFetch('return new Response(null, { status: 404 });')]);
  assert.notEqual(unavailable.status, 0);
  assert.match(unavailable.stderr, /v7\.6\.0.*404/);
  assert.equal((unavailable.stderr.match(/retry .* of 3/g) || []).length, 3);
  assert.deepEqual(unavailable.stderr.match(/^delay: \d+$/gm), ['delay: 2000', 'delay: 5000', 'delay: 10000']);

  const sums = ['llms.en.txt', 'llms-full.en.txt', 'llms.zh.txt', 'llms-full.zh.txt']
    .map((name) => `${'0'.repeat(64)}  ${name}\n`).join('');
  const mismatched = run(root, 'fetch-released-llms', ['--import', fakeFetch(`return new Response(url.endsWith('/SHA256SUMS') ? ${JSON.stringify(sums)} : 'tampered');`)]);
  assert.notEqual(mismatched.status, 0);
  assert.match(mismatched.stderr, /v7\.6\.0.*checksum mismatch/);
  assert.equal(existsSync(join(dist, '_llms')), false);
});

test('only the 404 HTML gets the same-origin version fallback, preserving query and fragment', (context) => {
  const { root, dist, asset } = fixture(context);
  const html = '<html><head></head><body></body></html>';
  asset('/404.html', html);
  asset('/guide/404.html', html);
  mkdirSync(join(root, '.vitepress/config'));
  writeFileSync(join(root, '.vitepress/config/version-pages.generated.mjs'), "export const KNOWN_VERSIONS = ['v6.5.0', 'v7.8.0-SNAPSHOT'];\n");
  const result = run(root, 'generate-version-404');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(readFileSync(join(dist, 'guide/404.html'), 'utf8'), html);
  const rendered = readFileSync(join(dist, '404.html'), 'utf8');
  assert.match(rendered, /<noscript[^>]*>.*href="\/".*href="\/zh\/".*<\/noscript>/);
  assert.equal(run(root, 'generate-version-404').status, 0);
  assert.equal(readFileSync(join(dist, '404.html'), 'utf8'), rendered);
  const script = rendered.match(/<script[^>]*>([\s\S]+?)<\/script>/)[1];
  for (const [pathname, destination] of [
    ['/v6.3.0-SNAPSHOT/guide/introduction?view=all#usage', '/guide/introduction?view=all#usage'],
    ['/zh/v6.3.1-SNAPSHOT/guide/introduction', '/zh/guide/introduction'],
    ['/v6.3.2-SNAPSHOT/zh/guide/introduction', '/zh/guide/introduction'],
    ['/v5.0.0/guide/missing', '/guide/missing'],
    ['/v7.7.2/', '/'],
    ['/zh/v7.7.2/', '/zh/'],
    ['/v7.7.2', '/'],
    ['/zh/v7.7.2', '/zh/'],
    ['/v7.7.2?view=all#usage', '/?view=all#usage'],
    ['/v6.5.0', undefined],
    ['/zh/v6.5.0', undefined],
    ['/v7.8.0-SNAPSHOT', undefined],
    ['/v7.7.2-other', undefined],
    ['/v6.5.0/guide/missing', undefined],
    ['/v7.8.0-SNAPSHOT/guide/missing', undefined],
    ['/guide/missing', undefined],
    ['/v6.3.0-SNAPSHOT//example.com/guide', undefined],
    ['/v7.7.2/\\example.com', undefined],
  ]) {
    const location = new URL(`https://dev.ultikits.com${pathname}`);
    let replaced;
    location.replace = (url) => { replaced = url; };
    runInNewContext(script, { location });
    assert.equal(replaced, destination, pathname);
  }
});
