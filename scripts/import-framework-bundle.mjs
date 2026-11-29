import { execFileSync } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

const prefix = 'META-INF/ultitools-docs/';
const migrationPath = 'migration/migrations.json';
const fragmentDir = '.framework-bundle';
const releaseRepo = 'https://repo1.maven.org/maven2';
const snapshotRepo = 'https://central.sonatype.com/repository/maven-snapshots';
const versionPattern = /^(\d+\.\d+\.\d+)(-SNAPSHOT)?$/;
const safePath = /^[A-Za-z0-9_-]+(?:\.[A-Za-z0-9_-]+)*(?:\/[A-Za-z0-9_-]+(?:\.[A-Za-z0-9_-]+)*)*$/;
const errorPath = /^errors\/(ULTI-\d{4})\.md$/;
const localeText = {
  en: {
    errors: 'This framework version ships no error-code reference. The bundled reference starts with 7.1.0.',
    migration: 'This framework version ships no migration table. The bundled table starts with 7.1.0.',
    columns: ['Old name', 'Kind', 'Status', 'Replacement', 'Since'],
  },
  zh: {
    errors: '此框架版本未附带错误码参考。框架自 7.1.0 起附带此参考。',
    migration: '此框架版本未附带迁移对照表。框架自 7.1.0 起附带此表。',
    columns: ['旧名', '类型', '状态', '替代写法', '起始版本'],
  },
};
const pages = {
  errors: 'guide/reference/errors.md',
  migration: 'guide/advanced/upgrading-to-7.md',
};
const decoder = new TextDecoder('utf-8', { fatal: true });

function run(command, args, context, maxBuffer = 8 * 1024 * 1024) {
  try {
    return execFileSync(command, args, { timeout: 90_000, maxBuffer, stdio: ['ignore', 'pipe', 'pipe'] });
  } catch (error) {
    const detail = error.stderr?.toString().trim() || error.code || error.message;
    throw new Error(`${context}: ${detail}`);
  }
}

function download(address, dest, maxBytes) {
  // The file: override is for local fixture repositories. Public repository
  // requests and all remote redirects remain HTTPS-only.
  const protocols = address.startsWith('file:') ? '=file' : '=https';
  const args = ['-fsSL', '--connect-timeout', '10', '--max-time', '75', '--retry', '2',
    '--retry-max-time', '75', '--proto', protocols, '--proto-redir', '=https',
    '--max-filesize', String(maxBytes), '--output', dest, address];
  run('curl', args, `curl download of ${address} failed`);
}

function downloadJar(version, numericVersion, snapshot, dir) {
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
  const jar = path.join(dir, 'framework.jar');
  download(`${artifactDir}/UltiTools-API-${jarVersion}.jar`, jar, 100 * 1024 * 1024);
  return { jar, jarVersion };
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

function renderError(file, text) {
  const [, code] = errorPath.exec(file);
  const [heading, ...rest] = text.replaceAll('\r\n', '\n').trimEnd().split('\n');
  if (!heading.startsWith(`# ${code}: `) || !heading.slice(code.length + 4).trim() ||
      !['## What it means', '## Typical causes', '## How to fix'].every((section) => rest.includes(section))) {
    throw new Error(`${file}: expected the error-code title and its three sections`);
  }
  // These pages are prose, not VitePress source templates. In particular an
  // include would resolve on the build machine instead of inside the JAR.
  if (/<!--|^[ \t]*<<<|\{\{|<\/?(?:script|style|template)\b/im.test(text)) {
    throw new Error(`${file}: unexpected VitePress directive or template markup`);
  }
  return `#${heading} {#${code.toLowerCase()}}\n${rest.map((line) => /^## /.test(line) ? `#${line}` : line).join('\n')}`;
}

function tableCell(text) {
  // Escape Markdown and HTML punctuation without interpreting the source as
  // markup; in particular a replacement can contain a literal pipe or <type>.
  return text.trim().replace(/\s+/g, ' ').replace(/[&<>|\\`*_~\[\]{}]/g, (char) => `&#${char.codePointAt(0)};`);
}

function migrationRows(text) {
  const data = parseJson(text, migrationPath);
  checkFormat(data, migrationPath);
  if (!Array.isArray(data.migrations)) throw new Error(`${migrationPath}: missing migrations array`);
  return data.migrations.map((row, index) => {
    const fields = ['oldQualifiedName', 'oldSimpleName', 'kind', 'replacement', 'since', 'migrationAnchor', 'severity'];
    if (!fields.every((key) => typeof row?.[key] === 'string' && row[key].trim()) ||
        !['class', 'annotation', 'method', 'config-key'].includes(row.kind) ||
        !['removed', 'deprecated'].includes(row.severity)) {
      throw new Error(`${migrationPath}: invalid migration row ${index + 1}`);
    }
    return [row.oldQualifiedName, row.kind, row.severity, row.replacement, row.since].map(tableCell);
  });
}

function readBundle(jar, version) {
  const listing = run('unzip', ['-Z1', jar], 'JAR listing failed').toString('utf8').split('\n');
  const bundleEntries = listing.filter((file) => file.startsWith(prefix)).map((file) => file.slice(prefix.length));
  if (bundleEntries.length === 0) {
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
  const errors = [...files].filter((file) => errorPath.test(file)).sort();
  if (errors.length === 0) throw new Error('index.json: no error-code pages');
  return { errors: errors.map((file) => renderError(file, read(file))), rows: migrationRows(read(migrationPath)) };
}

function fragmentName(type, locale) {
  return `${type}.${locale}.inc`;
}

function renderFragments(bundle) {
  const output = new Map();
  const tableRow = (cells) => `| ${cells.join(' | ')} |`;
  for (const [locale, text] of Object.entries(localeText)) {
    output.set(fragmentName('errors', locale), `${bundle ? bundle.errors.join('\n\n') : text.errors}\n`);
    output.set(fragmentName('migration', locale), `${bundle ? [tableRow(text.columns),
      tableRow(text.columns.map(() => '---')), ...bundle.rows.map(tableRow)].join('\n') : text.migration}\n`);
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

export function importFrameworkBundle(version, tree, { freeze = false } = {}) {
  const match = versionPattern.exec(version);
  if (!match) throw new Error(`invalid framework version: ${version}`);
  const includes = freeze ? archiveIncludes(tree) : [];
  if (freeze && includes.length === 0) return; // older archive source has no generated includes
  const dir = mkdtempSync(path.join(tmpdir(), 'framework-bundle-'));
  try {
    const { jar, jarVersion } = downloadJar(version, match[1], Boolean(match[2]), dir);
    const bundle = readBundle(jar, version);
    // Validate and render all fragments before writing any output.
    const fragments = renderFragments(bundle);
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
    const result = bundle ? `${bundle.errors.length} error code(s), ${bundle.rows.length} migration row(s)` : 'no documentation bundle; wrote bilingual placeholders';
    console.log(`import-framework-bundle: ${jarVersion}: ${result}`);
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
    if (args.length === 1 && args[0] === '--current') importFrameworkBundle(currentVersion(), 'docs/src');
    else if (args.length === 2 || (args.length === 3 && args[2] === '--freeze')) {
      importFrameworkBundle(args[0], args[1], { freeze: args[2] === '--freeze' });
    } else throw new Error('usage: import-framework-bundle.mjs --current | <version> <docs tree> [--freeze]');
  } catch (error) {
    console.error(`import-framework-bundle: ${error.message}`);
    process.exitCode = 1;
  }
}
