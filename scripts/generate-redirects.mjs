import { existsSync, readFileSync, writeFileSync } from 'node:fs';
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

function generatedRules(routes) {
  const { dist, released, removed } = routes;
  const { versions, withSplats } = retiredSnapshots(dist, released);
  const lines = removedVersionRules(routes);
  for (const version of versions) {
    const label = `${version}-SNAPSHOT`;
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
  const redirects = join('.vitepress', 'dist', '_redirects');
  if (!existsSync(redirects)) throw new Error(`${redirects} not found; run vitepress build first`);
  const checkOnly = process.argv[2] === '--check';
  const contents = checkOnly ? readFileSync(redirects, 'utf8') : groupRules([
    ...readFileSync(join('docs', 'public', '_redirects'), 'utf8').trimEnd().split(/\r?\n/),
    ...generatedRules(readReleaseRoutes()),
  ]);
  const { dynamic, statics } = checkRuleBudget(contents);
  if (!checkOnly) writeFileSync(redirects, contents);
  console.log(`generate-redirects: ${statics + dynamic} rules in Pages order (${statics} static, ${dynamic} dynamic)`);
} catch (error) {
  console.error(`generate-redirects: ${error.message}`);
  process.exitCode = 1;
}
