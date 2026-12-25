import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { copyFileSync, existsSync, mkdirSync, mkdtempSync, readFileSync, renameSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { pathToFileURL } from 'node:url';
import { parse, postprocess, preprocess } from 'micromark';
import { compareVersions } from './version-compare.mjs';

const prefix = 'META-INF/ultitools-docs/';
const migrationPath = 'migration/migrations.json';
const fragmentDir = '.framework-bundle';
const releaseRepo = 'https://repo1.maven.org/maven2';
const snapshotRepo = 'https://central.sonatype.com/repository/maven-snapshots';
const versionPattern = /^(\d+\.\d+\.\d+)(-SNAPSHOT)?$/;
const firstBundledVersion = '7.1.0';
const safePath = /^[A-Za-z0-9_-]+(?:\.[A-Za-z0-9_-]+)*(?:\/[A-Za-z0-9_-]+(?:\.[A-Za-z0-9_-]+)*)*$/;
const errorPath = /^errors\/(ULTI-\d{4})\.md$/;
const localeText = {
  en: {
    errors: `This framework version ships no error-code reference. The bundled reference starts with ${firstBundledVersion}.`,
    migration: `This framework version ships no migration table. The bundled table starts with ${firstBundledVersion}.`,
    snapshotErrors: 'The error-code reference is temporarily unavailable for this pre-release.',
    snapshotMigration: 'The migration table is temporarily unavailable for this pre-release.',
    columns: ['Old name', 'Kind', 'Status', 'Replacement', 'Since'],
  },
  zh: {
    errors: `此框架版本未附带错误码参考。框架自 ${firstBundledVersion} 起附带此参考。`,
    migration: `此框架版本未附带迁移对照表。框架自 ${firstBundledVersion} 起附带此表。`,
    snapshotErrors: '此预发行版本的错误码参考暂不可用。',
    snapshotMigration: '此预发行版本的迁移对照表暂不可用。',
    columns: ['旧名', '类型', '状态', '替代写法', '生效版本'],
  },
};
const pages = {
  errors: 'guide/reference/errors.md',
  migration: 'guide/advanced/upgrading-to-7.md',
};
const decoder = new TextDecoder('utf-8', { fatal: true });

class MissingToolError extends Error {}

// Without --retry-delay curl backs off 1, 2, 4, ... 32 seconds (63s in all) and
// honours Retry-After, which outlasts a short rate limit on a CI runner. A
// Retry-After that would run past --retry-max-time fails at once, without a retry.
export const curlRetryArgs = ['--retry', '6', '--retry-max-time', '150'];
// Above the worst case of one download: --retry-max-time, a last backoff, one attempt.
export const downloadTimeoutMs = 240_000;

function run(command, args, context, maxBuffer = 8 * 1024 * 1024, timeout = 90_000) {
  try {
    return execFileSync(command, args, { timeout, maxBuffer, stdio: ['ignore', 'pipe', 'pipe'] });
  } catch (error) {
    if (error.code === 'ENOENT') throw new MissingToolError(`missing required tool: ${command}`);
    const detail = error.stderr?.toString().trim() || error.code || error.message;
    throw new Error(`${context}: ${detail}`);
  }
}

function download(address, dest, maxBytes) {
  // The file: override is for local fixture repositories. Public repository
  // requests and all remote redirects remain HTTPS-only.
  const protocols = address.startsWith('file:') ? '=file' : '=https';
  const args = ['-fsSL', '--connect-timeout', '10', '--max-time', '25', ...curlRetryArgs,
    '--proto', protocols, '--proto-redir', '=https',
    '--max-filesize', String(maxBytes), '--output', dest, address];
  run('curl', args, `curl download of ${address} failed`, undefined, downloadTimeoutMs);
}

function downloadJar(version, numericVersion, snapshot, dir, cache) {
  const base = snapshot ? process.env.FRAMEWORK_BUNDLE_SNAPSHOT_REPO || snapshotRepo
    : process.env.FRAMEWORK_BUNDLE_RELEASE_REPO || releaseRepo;
  const artifactDir = `${base.replace(/\/$/, '')}/com/ultikits/UltiTools-API/${version}`;
  let jarVersion = version;
  if (snapshot) {
    const metadata = path.join(dir, 'maven-metadata.xml');
    download(`${artifactDir}/maven-metadata.xml`, metadata, 256 * 1024);
    const entries = readFileSync(metadata, 'utf8').replace(/<!--[\s\S]*?-->/g, '');
    const mainJar = [...entries.matchAll(/<snapshotVersion>([\s\S]*?)<\/snapshotVersion>/g)]
      .map(([, entry]) => entry)
      .filter((entry) => /<extension>\s*jar\s*<\/extension>/.test(entry) && !/<classifier\b/.test(entry));
    jarVersion = mainJar.length === 1 && /<value>\s*([^\s<]+)\s*<\/value>/.exec(mainJar[0])?.[1];
    if (!jarVersion || !jarVersion.startsWith(`${numericVersion}-`) ||
        !/^\d{8}\.\d{6}-\d+$/.test(jarVersion.slice(numericVersion.length + 1))) {
      throw new Error(`invalid main SNAPSHOT JAR version in ${artifactDir}/maven-metadata.xml`);
    }
  }
  const address = `${artifactDir}/UltiTools-API-${jarVersion}.jar`;
  const originKey = createHash('sha256').update(artifactDir).digest('hex');
  const cacheFile = cache ? path.join('.vitepress/cache/framework-bundles', originKey, `${jarVersion}.jar`) : null;
  if (cacheFile && existsSync(cacheFile)) return { jar: cacheFile, jarVersion };
  const jar = path.join(dir, 'framework.jar');
  download(address, jar, 100 * 1024 * 1024);
  return { jar, jarVersion, cacheFile };
}

function cacheJar(jar, cacheFile) {
  const cacheDir = path.dirname(cacheFile);
  mkdirSync(cacheDir, { recursive: true });
  const staging = mkdtempSync(path.join(cacheDir, '.staging-'));
  try {
    const staged = path.join(staging, 'framework.jar');
    copyFileSync(jar, staged);
    renameSync(staged, cacheFile);
  } finally {
    rmSync(staging, { recursive: true, force: true });
  }
}

function parseJson(text, name) {
  try {
    return JSON.parse(text);
  } catch (error) {
    throw new Error(`${name}: ${error.message}`);
  }
}

function checkFormat(data, name) {
  if (data?.formatVersion !== 1) {
    throw new Error(`${name}: unsupported formatVersion ${JSON.stringify(data?.formatVersion)} (expected 1)`);
  }
}

function escapeAngles(text) {
  return text.replaceAll('<', '&lt;').replaceAll('>', '&gt;');
}

function markdownEvents(markdown) {
  // 用 CommonMark 的代码段位置保留原始 Markdown；不让原始 HTML 吞掉后续文本。
  const parser = parse({ extensions: [{ disable: { null: ['htmlFlow', 'htmlText'] } }] });
  return postprocess(parser.document().write(preprocess()(markdown, undefined, true)));
}

function escapeMarkdownAngles(markdown, events, file) {
  // 实体已负责转义尖括号，保留成对的反斜杠即可。
  const escapeProse = (text) => {
    if (/^[ \t]*(?:>[ \t]*)?:::/m.test(text)) {
      throw new Error(`${file}: unexpected VitePress directive or template markup`);
    }
    return escapeAngles(text.replace(/\\+(?=[<>])/g,
      (slashes) => slashes.slice(0, slashes.length - slashes.length % 2)));
  };
  let result = '';
  let offset = 0;
  for (const [phase, token] of events) {
    if (phase !== 'enter' || token.start.offset < offset) continue;
    if (token.type === 'atxHeading' && token.start.offset > 0 && markdown.startsWith('##', token.start.offset)) {
      result += `${escapeProse(markdown.slice(offset, token.start.offset))}#`;
      offset = token.start.offset;
    } else if (['codeText', 'codeFenced', 'codeIndented'].includes(token.type)) {
      result += escapeProse(markdown.slice(offset, token.start.offset));
      result += markdown.slice(token.start.offset, token.end.offset);
      offset = token.end.offset;
    }
  }
  return result + escapeProse(markdown.slice(offset));
}

function renderError(file, text) {
  const [, code] = errorPath.exec(file);
  const [heading, ...rest] = text.replaceAll('\r\n', '\n').trimEnd().split('\n');
  if (!heading.startsWith(`# ${code}: `) || !heading.slice(code.length + 4).trim() ||
      !['## What it means', '## Typical causes', '## How to fix'].every((section) => rest.includes(section))) {
    throw new Error(`${file}: expected the error-code title and its three sections`);
  }
  const source = `#${heading} {#${code.toLowerCase()}}\n${rest.join('\n')}`;
  const markdown = escapeMarkdownAngles(source, markdownEvents(source), file);
  // VitePress 会在 Markdown 渲染前展开 include，即使它出现在代码块里。
  if (/<!--|^[ \t]*<<<|\{\{/m.test(markdown)) {
    throw new Error(`${file}: unexpected VitePress directive or template markup`);
  }
  return markdown;
}

function tableCell(text) {
  // Escape Markdown and HTML punctuation without interpreting the source as
  // markup; in particular a replacement can contain a literal pipe or <type>.
  return escapeAngles(text.trim().replace(/\s+/g, ' ').replace(/[&|\\`*_~\[\]{}]/g, (char) => `&#${char.codePointAt(0)};`));
}

function migrationRows(text) {
  const data = parseJson(text, migrationPath);
  checkFormat(data, migrationPath);
  if (!Array.isArray(data.migrations)) throw new Error(`${migrationPath}: missing migrations array`);
  return data.migrations.map((row, index) => {
    const fields = ['oldQualifiedName', 'oldSimpleName', 'kind', 'replacement', 'since', 'severity'];
    if (!fields.every((key) => typeof row?.[key] === 'string' && row[key].trim()) ||
        !['class', 'annotation', 'method', 'config-key'].includes(row.kind) ||
        !['removed', 'deprecated'].includes(row.severity)) {
      throw new Error(`${migrationPath}: invalid migration row ${index + 1}`);
    }
    return [row.oldQualifiedName, row.kind, row.severity, row.replacement, row.since].map(tableCell);
  });
}

function readBundle(jar, version, numericVersion, requireBundle) {
  const listing = run('unzip', ['-Z1', jar], 'JAR listing failed').toString('utf8').split('\n');
  const bundleEntries = listing.filter((file) => file.startsWith(prefix)).map((file) => file.slice(prefix.length));
  if (bundleEntries.length === 0) {
    if (requireBundle || compareVersions(numericVersion, firstBundledVersion) >= 0) {
      throw new Error(`${version}: JAR has no ${prefix} bundle`);
    }
    run('unzip', ['-tqq', jar], 'JAR integrity check failed');
    return null;
  }
  const counts = new Map();
  for (const name of bundleEntries) counts.set(name, (counts.get(name) ?? 0) + 1);
  if (!counts.has('index.json')) throw new Error('document bundle is missing index.json');
  const requireEntry = (name) => {
    if (!counts.has(name)) throw new Error(`missing indexed file: ${name}`);
    if (counts.get(name) !== 1) throw new Error(`duplicate JAR entry: ${name}`);
  };
  // Only known or index-validated names can reach unzip. Stream to stdout;
  // nothing in the JAR controls a path written on the build machine.
  const read = (name) => {
    requireEntry(name);
    return decoder.decode(run('unzip', ['-p', jar, prefix + name], `reading ${name} failed`, 1024 * 1024));
  };
  const index = parseJson(read('index.json'), 'index.json');
  checkFormat(index, 'index.json');
  if (index.frameworkVersion !== version) {
    throw new Error(`index.json: frameworkVersion ${JSON.stringify(index.frameworkVersion)} does not match ${version}`);
  }
  if (!Array.isArray(index.files)) throw new Error('index.json: missing files array');
  const files = new Set();
  for (const file of index.files) {
    if (typeof file !== 'string' || !safePath.test(file)) throw new Error(`index.json: unsafe path ${JSON.stringify(file)}`);
    if (files.has(file)) throw new Error(`index.json: duplicate path ${file}`);
    requireEntry(file);
    files.add(file);
  }
  if (!files.has('index.json') || !files.has(migrationPath)) {
    throw new Error(`index.json: expected index.json and ${migrationPath} in files array`);
  }
  const errors = [];
  const invalid = [];
  for (const file of [...files].sort()) {
    if (errorPath.test(file)) errors.push(file);
    else if (file.startsWith('errors/') && /\.md$/i.test(file)) invalid.push(file);
  }
  if (invalid.length > 0) {
    console.warn(`import-framework-bundle: warning: skipping invalid error-code filenames: ${invalid.join(', ')}`);
  }
  if (errors.length === 0) throw new Error('index.json: no error-code pages');
  return { errors: errors.map((file) => renderError(file, read(file))), rows: migrationRows(read(migrationPath)) };
}

function fragmentName(type, locale) {
  return `${type}.${locale}.inc`;
}

function renderFragments(bundle, snapshotUnavailable) {
  const output = new Map();
  const tableRow = (cells) => `| ${cells.join(' | ')} |`;
  for (const [locale, text] of Object.entries(localeText)) {
    const errors = bundle ? bundle.errors.join('\n\n') : snapshotUnavailable ? text.snapshotErrors : text.errors;
    const migration = bundle ? [tableRow(text.columns), tableRow(text.columns.map(() => '---')),
      ...bundle.rows.map(tableRow)].join('\n') : snapshotUnavailable ? text.snapshotMigration : text.migration;
    output.set(fragmentName('errors', locale), `${errors}\n`);
    output.set(fragmentName('migration', locale), `${migration}\n`);
  }
  return output;
}

function archiveIncludes(tree) {
  return Object.keys(localeText).flatMap((locale) => Object.entries(pages).flatMap(([type, page]) => {
    const file = path.join(tree, ...(locale === 'en' ? [] : [locale]), page);
    if (!existsSync(file)) return [];
    const name = fragmentName(type, locale);
    const up = locale === 'en' ? '../../' : '../../../';
    const include = `<!-- @include: ${up}${fragmentDir}/${name} -->`;
    const source = readFileSync(file, 'utf8');
    return source.includes(include) ? [{ file, name, include, source }] : [];
  }));
}

function strictFromEnv() {
  const raw = process.env.FRAMEWORK_BUNDLE_STRICT ?? '';
  const value = raw.trim().toLowerCase();
  if (value === '' || value === '0' || value === 'false') return false;
  if (value === '1' || value === 'true') return true;
  throw new Error(`FRAMEWORK_BUNDLE_STRICT must be 1/true or 0/false (or empty), got ${JSON.stringify(raw)}`);
}

export function importFrameworkBundle(version, tree, { freeze = false, injectedSnapshot = false, cache = false } = {}) {
  const match = versionPattern.exec(version);
  if (!match) throw new Error(`invalid framework version: ${version}`);
  const snapshot = Boolean(match[2]);
  const lenient = injectedSnapshot && snapshot && !freeze && !strictFromEnv();
  const includes = freeze ? archiveIncludes(tree) : [];
  if (freeze && includes.length === 0) return; // older archive source has no generated includes
  const dir = mkdtempSync(path.join(tmpdir(), 'framework-bundle-'));
  try {
    let artifact, bundle, fallback;
    try {
      artifact = downloadJar(version, match[1], snapshot, dir, cache);
      bundle = readBundle(artifact.jar, version, match[1], lenient);
    } catch (error) {
      if (!lenient || error instanceof MissingToolError) throw error;
      fallback = error;
    }
    if (!fallback && artifact.cacheFile) cacheJar(artifact.jar, artifact.cacheFile);
    // Validate and render all fragments before writing any output.
    const fragments = renderFragments(bundle, Boolean(fallback));
    if (freeze) {
      for (const { file, name, include, source } of includes) {
        const fragment = fragments.get(name).trimEnd().replaceAll('\n', source.includes('\r\n') ? '\r\n' : '\n');
        writeFileSync(file, source.replace(include, () => fragment));
      }
    } else {
      const dest = path.join(tree, fragmentDir);
      mkdirSync(dest, { recursive: true });
      for (const [name, content] of fragments) writeFileSync(path.join(dest, name), content);
    }
    if (fallback) {
      const cause = fallback.message.replace(/[\r\n]+/g, ' ');
      console.warn([
        '=== WARNING: SNAPSHOT FRAMEWORK BUNDLE PLACEHOLDERS ===',
        `::warning::Framework documentation bundle for ${version} is temporarily unavailable; wrote bilingual placeholders.`,
        `Cause: ${cause}`,
        '=======================================================',
      ].join('\n'));
    } else {
      const result = bundle ? `${bundle.errors.length} error code(s), ${bundle.rows.length} migration row(s)` : 'no documentation bundle; wrote bilingual placeholders';
      console.log(`import-framework-bundle: ${artifact.jarVersion}: ${result}`);
    }
    return bundle ? 'real' : 'placeholder';
  } finally {
    rmSync(dir, { recursive: true, force: true });
  }
}

function currentVersion() {
  const config = readFileSync('.vitepress/config.mts', 'utf8');
  const matches = [...config.matchAll(/^\s*current:\s*['"]v(\d+\.\d+\.\d+)['"]/gm)];
  if (matches.length !== 1) throw new Error('expected one release version at versionsConfig.current in .vitepress/config.mts');
  return matches[0][1];
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  try {
    const args = process.argv.slice(2);
    if (args.length === 1 && args[0] === '--current') importFrameworkBundle(currentVersion(), 'docs/src', { cache: true });
    else if (args.length === 2 || (args.length === 3 && args[2] === '--freeze')) {
      importFrameworkBundle(args[0], args[1], { freeze: args[2] === '--freeze' });
    } else throw new Error('usage: import-framework-bundle.mjs --current | <version> <docs tree> [--freeze]');
  } catch (error) {
    console.error(`import-framework-bundle: ${error.message}`);
    process.exitCode = 1;
  }
}
