import { existsSync, readFileSync, statSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { LLMS_NAMES, LOCALES, readReleaseRoutes, removedVersionRules } from './released-doc-routes.mjs';
import { retiredSnapshots, snapshotSplats } from './snapshot-redirect-window.mjs';

function ruleSource(line) {
  const source = line.trim().split(/\s+/, 1)[0];
  return source.startsWith('#') ? '' : source;
}

function isDynamic(source) {
  return /\*|:[A-Za-z]\w*/.test(source);
}

function groupRules(lines) {
  const statics = [];
  const dynamics = [];
  let leading = [];
  for (const line of lines) {
    const source = ruleSource(line);
    if (!source) {
      leading.push(line);
      continue;
    }
    const group = isDynamic(source) ? dynamics : statics;
    group.push(...leading, line);
    leading = [];
  }
  return `${[...statics, ...dynamics, ...leading].join('\n').trimEnd()}\n`;
}

function checkRuleBudget(contents) {
  let dynamic = 0;
  let statics = 0;
  for (const [index, line] of contents.split('\n').entries()) {
    const source = ruleSource(line);
    if (!source) continue;
    if (isDynamic(source)) {
      dynamic++;
    } else {
      if (dynamic) throw new Error(`line ${index + 1}: static redirect ${source} follows a dynamic redirect`);
      statics++;
    }
  }
  if (dynamic > 90) throw new Error(`${dynamic} dynamic rules exceed the limit of 90`);
  if (statics > 1800) throw new Error(`${statics} static rules exceed the limit of 1800`);
  return { dynamic, statics };
}

function checkStaticTargets(contents, dist) {
  const rules = [];
  const bySource = new Map();
  const functionRoutes = new Map([
    ['/api/', 'functions/api/index.js'],
    ['/api/version-wrapper', 'functions/api/[[path]].js'],
  ]);
  const isFile = (file) => statSync(file, { throwIfNoEntry: false })?.isFile() === true;
  const pathname = (target) => target.split(/[?#]/, 1)[0];
  const hasAsset = (route) => {
    if (!/^\/(?!\/)/.test(route) || route.split('/').includes('..')) return false;
    const local = join(dist, route);
    if (route.endsWith('/')) return isFile(join(local, 'index.html'));
    return isFile(local) || (!/\.(md|html|txt)$/.test(route)
      && (isFile(`${local}.html`) || isFile(join(local, 'index.html'))));
  };
  for (const [index, line] of contents.split('\n').entries()) {
    const source = ruleSource(line);
    if (!source || isDynamic(source)) continue;
    const [, target, status = '302'] = line.trim().split(/\s+/);
    const rule = { source, target, status, line: index + 1 };
    if (!bySource.has(source)) bySource.set(source, rule);
    if (status === '301') rules.push(rule);
  }
  const resolves = (target) => {
    const visited = new Set();
    let route = pathname(target);
    while (!visited.has(route)) {
      visited.add(route);
      if (functionRoutes.has(route) && isFile(functionRoutes.get(route))) return true;
      const rule = bySource.get(route);
      if (!rule) return hasAsset(route);
      route = pathname(rule.target);
      if (rule.status === '200') return hasAsset(route);
    }
    return false;
  };
  for (const { line, source, target } of rules) {
    if (!resolves(target)) throw new Error(`line ${line}: static 301 ${source} → ${target} does not resolve to a Pages asset or Function`);
  }
  return rules.length;
}

function generatedRules(routes) {
  const { dist, released, removed } = routes;
  const { versions, withSplats, skipped } = retiredSnapshots(dist, released);
  const lines = removedVersionRules(routes);
  for (const version of [...versions, ...skipped]) {
    const label = `${version}-SNAPSHOT`;
    for (const locale of LOCALES) {
      const home = `${locale || '/index'}.md`;
      lines.push(`${locale}/${label}.md ${home} 301`, `${locale}/${label}/index.md ${home} 301`);
    }
    if (skipped.includes(version)) {
      // Only guide pages and homepages existed here. Keep unissued llms bundles at 404.
      for (const prefix of [`/${label}`, `/zh/${label}`, `/${label}/zh`]) {
        const locale = prefix === `/${label}` ? '' : '/zh';
        lines.push(`${prefix}/guide/* ${locale}/guide/:splat 301`, `${prefix} ${locale}/ 301`,
          `${prefix}/ ${locale}/ 301`, `${prefix}/index.html ${locale}/ 301`);
      }
      continue;
    }
    for (const name of LLMS_NAMES) {
      for (const locale of LOCALES) {
        const target = `${locale}/${version}/${name}`;
        const asset = removed.includes(version) ? `/_llms${target}` : target;
        if (!existsSync(join(dist, asset))) throw new Error(`missing release bundle ${asset}; refusing to generate a snapshot fallback`);
        lines.push(`${locale}/${label}/${name} ${target} 301`);
        if (locale) lines.push(`/${label}${locale}/${name} ${target} 301`);
      }
    }
    const [oldZh, zh, en] = snapshotSplats(version);
    const splat = withSplats.includes(version);
    if (splat) lines.push(oldZh, zh);
    lines.push(`/zh/${label} /zh/ 301`);
    if (splat) lines.push(en);
    lines.push(`/${label} / 301`);
  }
  return lines;
}

try {
  const dist = join('.vitepress', 'dist');
  const redirects = join(dist, '_redirects');
  if (!existsSync(redirects)) throw new Error(`${redirects} not found; run vitepress build first`);
  const checkOnly = process.argv[2] === '--check';
  const contents = checkOnly ? readFileSync(redirects, 'utf8') : groupRules([
    ...readFileSync(join('docs', 'public', '_redirects'), 'utf8').trimEnd().split(/\r?\n/),
    ...generatedRules(readReleaseRoutes()),
  ]);
  const { dynamic, statics } = checkRuleBudget(contents);
  if (checkOnly) {
    const checked = checkStaticTargets(contents, dist);
    console.log(`generate-redirects: verified ${checked} static 301 targets`);
  } else {
    writeFileSync(redirects, contents);
  }
  console.log(`generate-redirects: ${statics + dynamic} rules in Pages order (${statics} static, ${dynamic} dynamic)`);
} catch (error) {
  console.error(`generate-redirects: ${error.message}`);
  process.exitCode = 1;
}
