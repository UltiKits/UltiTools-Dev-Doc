// Downloads the alpha branch's docs/src, examples/src, and sidebar.{en,zh}.mts,
// rewrites the injected markdown's code-snippet references to point at a
// SNAPSHOT-only examples mirror, and lands everything under
// docs/archive/v<framework snapshot>/ (e.g. v6.4.0-SNAPSHOT), examples-snapshot/, and
// .vitepress/config/.snapshot-source/.
//
// Why this matters: alpha's docs/src references 76 unique example paths, 12 of
// which do not exist in this branch's examples/src (03-RESEARCH.md, real
// measurement). VitePress's snippet renderer calls fs.statSync(src).isFile()
// before it ever checks fs.existsSync(src) (node_modules/vitepress/dist/node/
// chunk-D3CUZ4fa.js, 1.6.4) — a missing file is an uncaught ENOENT that kills
// the whole build, not the "Code snippet path not found" message the plugin's
// own source appears to promise (RESEARCH Pitfall 2). So this script must
// inject examples/src alongside docs/src and rewrite every reference to the
// SNAPSHOT-only mirror, then positively verify each rewritten reference
// resolves on disk before declaring success — leaving that check to VitePress
// is not an option, it will crash instead of skipping.
//
// Fail-closed on purpose, at every step: an unreachable alpha ref, a
// truncated/corrupt tarball, a missing tar member, or a snippet reference that
// still doesn't resolve after rewriting all exit non-zero with a reason
// printed to stderr (prefixed "inject-alpha: "). Getting the alpha tree is
// this side's own infrastructure; if it fails silently, nobody would notice
// the deployed site is missing a version (D-44, 03-CONTEXT.md).
//
// Every path this script writes to (docs/archive/v*-SNAPSHOT/,
// examples-snapshot/, .vitepress/config/.snapshot-source/) is gitignored, not
// committed — a committed copy would be byte-identical to a stale run and
// would silently mask a failed build-time injection instead of failing
// closed, the same reasoning as .gitignore's
// functions/api/_shared/version.generated.js entry.

import { execFileSync } from 'node:child_process';
import {
  mkdtempSync,
  mkdirSync,
  rmSync,
  cpSync,
  readdirSync,
  readFileSync,
  writeFileSync,
  existsSync,
  lstatSync,
} from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { compareVersions } from './version-compare.mjs';
import { curlRetryArgs, importFrameworkBundle } from './import-framework-bundle.mjs';

// ALPHA_REPO / ALPHA_REF exist solely to let a fault-injection run point this
// script at a ref/repo that cannot resolve, so D-44's fail-closed posture and
// D-41's judge-emptiness-not-exit-code behavior can be demonstrated end to
// end instead of only asserted (03-01-PLAN.md Task 2). They are not
// production configuration — Cloudflare Pages' Build command never sets
// them, and the default values below are the real upstream.
const ALPHA_REPO = process.env.ALPHA_REPO || 'UltiKits/UltiTools-Dev-Doc';
const ALPHA_REF = process.env.ALPHA_REF || 'alpha';
const ALPHA_COMMIT = process.env.ALPHA_COMMIT || '';

// The snapshot label (v<X.Y.Z>-SNAPSHOT) is not written in this repository.
// It is read from the framework's own pom.xml on its main branch, pinned to
// the sha git ls-remote resolved, and handed to every consumer through
// .vitepress/config/.snapshot-source/snapshot-version.json (step 4) and
// docs/public/snapshot-status.json (step 8). Before this, the label was
// hard-coded in seven places and kept saying v6.3.0-SNAPSHOT after 6.3.0
// shipped. FRAMEWORK_REPO / FRAMEWORK_REF exist for fault injection only,
// like ALPHA_REPO / ALPHA_REF above.
const FRAMEWORK_REPO = process.env.FRAMEWORK_REPO || 'UltiKits/UltiTools-Reborn';
const FRAMEWORK_REF = process.env.FRAMEWORK_REF || 'main';
const EXAMPLES_DEST = path.join('examples-snapshot', 'src');
const SIDEBAR_SOURCE_DEST = path.join('.vitepress', 'config', '.snapshot-source');

const OLD_SNIPPET_PREFIX = '@/../examples/';
const NEW_SNIPPET_PREFIX = '@/../examples-snapshot/';

function fail(reason) {
  console.error(`inject-alpha: ${reason}`);
  process.exit(1);
}

// Returns the text content of every <version> element that is a direct child
// of <project>. A regex over the whole file would also match <parent>,
// dependency and plugin versions; tracking element depth does not.
function topLevelProjectVersions(xml) {
  const body = xml.replace(/<!--[\s\S]*?-->/g, '').replace(/<\?[\s\S]*?\?>/g, '');
  const tag = /<(\/?)([A-Za-z_][\w.:-]*)[^>]*?(\/?)>/g;
  const found = [];
  let depth = 0;
  let m;
  while ((m = tag.exec(body)) !== null) {
    const [, closing, name, selfClosing] = m;
    if (closing) { depth -= 1; continue; }
    if (selfClosing) continue;
    depth += 1;
    if (depth === 2 && name === 'version') {
      const end = body.indexOf('</version>', tag.lastIndex);
      if (end === -1) return found;
      found.push(body.slice(tag.lastIndex, end).trim());
    }
  }
  return found;
}

// Fail-closed like every other step here: an unreachable framework repo, a
// pom without exactly one top-level <version>, a release version (the window
// between a release commit and the next -SNAPSHOT bump), or a snapshot that is
// not newer than this site's current release all stop the injection. A guessed
// label would publish alpha content under a wrong version.
function resolveFrameworkSnapshot() {
  let out;
  try {
    out = execFileSync('git', ['ls-remote', `https://github.com/${FRAMEWORK_REPO}.git`, `refs/heads/${FRAMEWORK_REF}`], { encoding: 'utf-8' });
  } catch (err) {
    fail(`git ls-remote failed for ref "${FRAMEWORK_REF}" of ${FRAMEWORK_REPO}: ${err.message}`);
  }
  const sha = out.split('\t')[0].trim();
  if (!/^[0-9a-f]{40}$/.test(sha)) {
    fail(`ref "${FRAMEWORK_REF}" not found in ${FRAMEWORK_REPO} (git ls-remote returned "${out.trim()}")`);
  }
  const pomUrl = `https://raw.githubusercontent.com/${FRAMEWORK_REPO}/${sha}/pom.xml`;
  // Into a file, which curl empties before a retry; it cannot take back bytes
  // already written to stdout.
  const pomDir = mkdtempSync(path.join(tmpdir(), 'inject-alpha-pom-'));
  const pomPath = path.join(pomDir, 'pom.xml');
  let pom;
  let downloadError;
  try {
    execFileSync('curl', ['-sS', '--fail', '--location', '--connect-timeout', '10', '--max-time', '60', ...curlRetryArgs, '--output', pomPath, pomUrl]);
    pom = readFileSync(pomPath, 'utf-8');
  } catch (err) {
    downloadError = err;
  } finally {
    rmSync(pomDir, { recursive: true, force: true });
  }
  if (downloadError) fail(`curl download of ${pomUrl} failed: ${downloadError.message}`);
  const versions = topLevelProjectVersions(pom);
  if (versions.length !== 1) {
    fail(`expected exactly one top-level <version> in ${pomUrl}, found ${versions.length}: ${JSON.stringify(versions)}`);
  }
  const pomVersion = versions[0];
  const match = /^(\d+\.\d+\.\d+)-SNAPSHOT$/.exec(pomVersion);
  if (!match) {
    fail(`${FRAMEWORK_REPO}@${FRAMEWORK_REF} pom version is "${pomVersion}", not X.Y.Z-SNAPSHOT. ` +
      'The framework is between a release commit and its next -SNAPSHOT bump; refusing to invent a label.');
  }
  const config = readFileSync(path.join('.vitepress', 'config.mts'), 'utf-8');
  const current = [...config.matchAll(/^\s*current:\s*['"]v?(\d+\.\d+\.\d+)['"]/gm)];
  if (current.length !== 1) {
    fail(`expected exactly one versionsConfig "current:" key in .vitepress/config.mts, found ${current.length}`);
  }
  if (compareVersions(match[1], current[0][1]) <= 0) {
    fail(`framework snapshot ${pomVersion} is not newer than this site's current release v${current[0][1]}; ` +
      'a snapshot label at or below a released version would collide with or precede a release tree.');
  }
  return { label: `v${pomVersion}`, pomVersion, repo: FRAMEWORK_REPO, ref: FRAMEWORK_REF, sha };
}

// ── 1. Resolve the alpha commit sha ────────────────────────────────────────
// git ls-remote returns empty output + exit code 0 for a ref that does not
// exist — it must be judged on emptiness, not on exit code (RESEARCH
// Pitfall 3, D-41).
function resolveAlphaCommit() {
  if (ALPHA_COMMIT) {
    if (!/^[0-9a-f]{40}$/.test(ALPHA_COMMIT)) fail('ALPHA_COMMIT must be a 40-hex-char SHA');
    return ALPHA_COMMIT;
  }

  let lsRemoteOutput;
  try {
    lsRemoteOutput = execFileSync(
      'git',
      ['ls-remote', `https://github.com/${ALPHA_REPO}.git`, ALPHA_REF],
      { encoding: 'utf-8' }
    );
  } catch (err) {
    fail(`git ls-remote failed for ref "${ALPHA_REF}" of ${ALPHA_REPO}: ${err.message}`);
  }

  const sha = lsRemoteOutput.split('\t')[0].trim();
  if (!sha) {
    if (/^refs\/pull\/\d+\/merge$/.test(ALPHA_REF)) {
      fail(`merge ref "${ALPHA_REF}" is unavailable; resolve any PR conflicts and trigger a new run`);
    }
    fail(`ref "${ALPHA_REF}" not found in ${ALPHA_REPO} (git ls-remote returned no output)`);
  }
  if (!/^[0-9a-f]{40}$/.test(sha)) {
    fail(`git ls-remote returned a value that is not a 40-hex-char sha: "${sha}"`);
  }
  return sha;
}

const commitSha = resolveAlphaCommit();
const framework = resolveFrameworkSnapshot();
const SNAPSHOT_VERSION = framework.label;
const ARCHIVE_DEST = path.join('docs', 'archive', SNAPSHOT_VERSION);

// ── 2. Download the tarball ─────────────────────────────────────────────────
const tmpDir = mkdtempSync(path.join(tmpdir(), 'inject-alpha-'));
const tarballPath = path.join(tmpDir, 'alpha.tar.gz');
const extractDir = path.join(tmpDir, 'extract');
mkdirSync(extractDir, { recursive: true });

// Download by the resolved commit sha, not by branch name (WR-01,
// 03-REVIEW.md; coordinator WARNING). codeload.github.com's
// refs/heads/<name> path always serves the branch's CURRENT tip at
// request time — if alpha moved in the window between the git ls-remote
// call above and this download completing, a by-branch-name URL would
// silently download a different commit than the one already recorded as
// commitSha, and every downstream consumer of that value (frontmatter
// alphaCommit, the entry-page banners, docs/public/snapshot-status.json,
// and the nightly workflow's debounce comparison against that JSON) would
// then be wrong about what was actually injected. codeload also accepts a
// commit-ish directly in place of refs/heads/<name> (verified: `curl
// https://codeload.github.com/<owner>/<repo>/tar.gz/<full-40-char-sha>`
// returns the exact tree at that commit, with a top-level directory named
// `<repo>-<full-sha>`), which pins the download to exactly the commit
// already resolved, closing the race window entirely.
const tarballUrl = `https://codeload.github.com/${ALPHA_REPO}/tar.gz/${commitSha}`;
try {
  execFileSync('curl', [
    '-sS',
    '--fail',
    '--location',
    '--connect-timeout', '10',
    '--max-time', '60',
    ...curlRetryArgs,
    '-o', tarballPath,
    tarballUrl,
  ]);
} catch (err) {
  if (ALPHA_COMMIT && err.status === 22) {
    fail(`event merge commit ${commitSha} is unavailable from codeload: ${err.message}`);
  }
  fail(`curl download of ${tarballUrl} failed: ${err.message}`);
}

try {
  execFileSync('gzip', ['-t', tarballPath]);
} catch (err) {
  fail(`downloaded tarball failed gzip integrity check (gzip -t): ${err.message}`);
}

// ── 3. Extract exactly the four members this injection needs ───────────────
// No wildcards, no --absolute-names: GNU tar exits non-zero with "Not found
// in archive" for any listed member that is missing, which is this step's
// fail-closed guarantee (D-42, D-45 — sidebar sources are required here too,
// not just docs/src and examples/src).
// topDir matches the download-by-sha URL above (codeload names the
// top-level directory <repo>-<full-40-char-sha> for a commit-ish
// download, verified against a real download — this is a different shape
// than the <repo>-<branch-name> directory a refs/heads/ download
// produces, which is why this must be derived from commitSha rather than
// ALPHA_REF now that step 2 downloads by sha).
const repoName = ALPHA_REPO.split('/')[1] ?? ALPHA_REPO;
const topDir = `${repoName}-${commitSha}`;
const members = [
  `${topDir}/docs/src`,
  `${topDir}/examples/src`,
  `${topDir}/.vitepress/config/sidebar.en.mts`,
  `${topDir}/.vitepress/config/sidebar.zh.mts`,
];

// ── 3a. Validate member names and bound extracted size BEFORE extraction ──
// A remote tarball is a trust boundary (T-03-01/T-03-02 in
// 03-01-PLAN.md's threat register): reject path-escape attempts and cap
// decompressed size before tar ever writes a byte to disk, rather than
// relying on GNU tar's own undocumented-here, version-dependent handling
// of '..' path segments (03-REVIEW.md CR-02).
const MAX_UNCOMPRESSED_BYTES = 200 * 1024 * 1024; // real tree is ~1.7MB uncompressed; generous headroom, still bounds a gzip-bomb-style archive
let tarListing;
try {
  tarListing = execFileSync('tar', ['-tvzf', tarballPath], { encoding: 'utf-8' });
} catch (err) {
  fail(`tar -tvzf listing of ${tarballPath} failed: ${err.message}`);
}
const isUnderAMember = (entryPath) =>
  members.some((m) => entryPath === m || entryPath.startsWith(`${m}/`));
const escapeAttempts = [];
let totalUncompressedBytes = 0;
for (const line of tarListing.split('\n')) {
  if (!line.trim()) continue;
  // GNU tar -tv format: "<mode> <owner/group> <size> <date> <time> <name>",
  // with a symlink member appending " -> <target>" after <name> — verified
  // against a real GNU tar -tvzf run on a synthetic symlink tarball
  // (03-01-SUMMARY.md Gap Closure). Splitting on " -> " before use handles
  // both shapes with one code path.
  const fields = line.trim().split(/\s+/);
  if (fields.length < 6) continue;
  const size = Number(fields[2]);
  const entryPath = fields.slice(5).join(' ').split(' -> ')[0];
  if (!isUnderAMember(entryPath)) continue;
  if (!Number.isNaN(size)) totalUncompressedBytes += size;
  if (entryPath.startsWith('/') || entryPath.split('/').includes('..')) {
    escapeAttempts.push(entryPath);
  }
}
if (escapeAttempts.length > 0) {
  fail(`refusing to extract: path-escape attempt in tar member name(s): ${escapeAttempts.join(', ')}`);
}
if (totalUncompressedBytes > MAX_UNCOMPRESSED_BYTES) {
  fail(`refusing to extract: decompressed size of extracted members (${totalUncompressedBytes} bytes) exceeds the ${MAX_UNCOMPRESSED_BYTES}-byte cap`);
}

try {
  execFileSync('tar', [
    '-xzf', tarballPath,
    '--strip-components=1',
    '-C', extractDir,
    ...members,
  ]);
} catch (err) {
  fail(`tar extraction of ${members.join(', ')} failed: ${err.message}`);
}

// ── 3b. Reject any non-regular-file, non-directory extracted entries ──────
// The concrete threat is a symlink member (empirically confirmed: GNU tar
// extracts a symlink verbatim with exit 0, and fs.cpSync/readFileSync/
// writeFileSync all follow it rather than erroring — 03-REVIEW.md CR-02),
// but this also fail-closes on hardlinks, devices, fifos, and sockets: no
// filesystem entry other than a regular file or a directory has a
// legitimate reason to exist in a documentation tree, and every other type
// is a way for extracted content to alias something outside the tree that
// this script's later readFileSync/writeFileSync/cpSync passes (steps
// 4-7) would then read from or write through without knowing it.
//
// fs.Dirent's isSymbolicLink()/isFile()/isDirectory() reflect the raw
// directory-entry type from the OS readdir call (d_type) and do NOT
// dereference the entry — this correctly identifies a symlink as a
// symlink instead of silently reporting whatever it points to.
function assertOnlyRegularFilesAndDirs(dir) {
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isSymbolicLink()) {
      fail(`refusing to inject: symlink member found in alpha's tree: ${full}`);
    } else if (entry.isDirectory()) {
      assertOnlyRegularFilesAndDirs(full);
    } else if (!entry.isFile()) {
      fail(`refusing to inject: non-regular-file member found in alpha's tree (not a file, directory, or symlink — device/fifo/socket?): ${full}`);
    }
  }
}
assertOnlyRegularFilesAndDirs(path.join(extractDir, 'docs', 'src'));
assertOnlyRegularFilesAndDirs(path.join(extractDir, 'examples', 'src'));
for (const rel of ['.vitepress/config/sidebar.en.mts', '.vitepress/config/sidebar.zh.mts']) {
  const full = path.join(extractDir, rel);
  if (!lstatSync(full).isFile()) {
    fail(`refusing to inject: sidebar source member is not a regular file: ${full}`);
  }
}

// Generate against the snapshot version in the staged tree, not the current
// release tree. The include fragments travel with alpha's pages in the copy.
let frameworkBundle;
try {
  frameworkBundle = importFrameworkBundle(framework.pomVersion, path.join(extractDir, 'docs', 'src'), { injectedSnapshot: true, cache: true });
} catch (error) {
  fail(`framework documentation bundle: ${error.message}`);
}

// ── 4. Land the three destinations, replacing whatever was there before ────
// Every SNAPSHOT tree goes, not only this run's label: after a framework
// version bump the previous label's directory would otherwise stay on disk and
// be built as an extra, sidebar-less version.
mkdirSync(path.dirname(ARCHIVE_DEST), { recursive: true });
for (const entry of readdirSync(path.dirname(ARCHIVE_DEST), { withFileTypes: true })) {
  if (entry.isDirectory() && /^v\d+\.\d+\.\d+-SNAPSHOT$/.test(entry.name)) {
    rmSync(path.join(path.dirname(ARCHIVE_DEST), entry.name), { recursive: true, force: true });
  }
}
cpSync(path.join(extractDir, 'docs', 'src'), ARCHIVE_DEST, { recursive: true });

rmSync(EXAMPLES_DEST, { recursive: true, force: true });
mkdirSync(path.dirname(EXAMPLES_DEST), { recursive: true });
cpSync(path.join(extractDir, 'examples', 'src'), EXAMPLES_DEST, { recursive: true });

rmSync(SIDEBAR_SOURCE_DEST, { recursive: true, force: true });
mkdirSync(SIDEBAR_SOURCE_DEST, { recursive: true });
cpSync(
  path.join(extractDir, '.vitepress', 'config', 'sidebar.en.mts'),
  path.join(SIDEBAR_SOURCE_DEST, 'sidebar.en.mts')
);
cpSync(
  path.join(extractDir, '.vitepress', 'config', 'sidebar.zh.mts'),
  path.join(SIDEBAR_SOURCE_DEST, 'sidebar.zh.mts')
);
// The one place the snapshot label is written down for the build.
// scripts/generate-snapshot-sidebar.mjs turns it into the snapshotVersion
// export; scripts/snapshot-version.mjs prints it for shell checks.
writeFileSync(
  path.join(SIDEBAR_SOURCE_DEST, 'snapshot-version.json'),
  `${JSON.stringify({
    version: SNAPSHOT_VERSION,
    frameworkRepo: framework.repo,
    frameworkRef: framework.ref,
    frameworkCommit: framework.sha,
    pomVersion: framework.pomVersion,
  }, null, 2)}\n`
);

// ── 5. Rewrite code-snippet references, then assert zero residual + every
//       rewritten reference exists on disk ─────────────────────────────────
function walkMarkdownFiles(dir) {
  const results = [];
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      results.push(...walkMarkdownFiles(full));
    } else if (entry.isFile() && entry.name.endsWith('.md')) {
      results.push(full);
    }
  }
  return results;
}

const mdFiles = walkMarkdownFiles(ARCHIVE_DEST);
let replacedCount = 0;
let touchedFiles = 0;

for (const file of mdFiles) {
  const content = readFileSync(file, 'utf-8');
  if (!content.includes(OLD_SNIPPET_PREFIX)) continue;
  const occurrences = content.split(OLD_SNIPPET_PREFIX).length - 1;
  const rewritten = content.replaceAll(OLD_SNIPPET_PREFIX, NEW_SNIPPET_PREFIX);
  writeFileSync(file, rewritten);
  replacedCount += occurrences;
  touchedFiles += 1;
}

// Zero-residual assertion: the old prefix must not appear anywhere in the
// injected tree after rewriting.
const residual = [];
for (const file of mdFiles) {
  const content = readFileSync(file, 'utf-8');
  if (content.includes(OLD_SNIPPET_PREFIX)) residual.push(file);
}
if (residual.length > 0) {
  fail(`residual "${OLD_SNIPPET_PREFIX}" reference(s) found after rewrite in: ${residual.join(', ')}`);
}

// Positive-existence assertion: every rewritten reference must resolve to a
// real file. VitePress will not skip a missing one — it throws an uncaught
// ENOENT before it ever gets to check existsSync (Pitfall 2), so this check
// cannot be deferred to the build.
const snippetRefPattern = new RegExp(
  `<<<\\s+${NEW_SNIPPET_PREFIX.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}(\\S+)`,
  'g'
);
const missing = [];
for (const file of mdFiles) {
  const content = readFileSync(file, 'utf-8');
  for (const match of content.matchAll(snippetRefPattern)) {
    const relPath = path.join('examples-snapshot', match[1]);
    if (!existsSync(relPath)) missing.push(`${file} -> ${relPath}`);
  }
}
if (missing.length > 0) {
  fail(`rewritten snippet reference(s) do not exist on disk:\n${missing.join('\n')}`);
}

// ── 5b. Rewrite absolute body links to carry the SNAPSHOT prefix ───────────
// VitePress's dead-link ignore predicate is called as ignore(url) — the
// target URL only, never the linking page (shouldIgnoreDeadLink,
// node_modules/vitepress/dist/node/chunk-D3CUZ4fa.js) — so a predicate
// cannot tell "this dead link came from SNAPSHOT content" from "this dead
// link's target happens to coincide with a SNAPSHOT page" by inspecting
// the URL alone (03-REVIEW.md CR-01; coordinator BLOCKER 2). The fix is to
// make that provenance exist in the URL itself: rewrite every absolute
// body link alpha writes (e.g. /api/version-wrapper, a page Phase 1
// removed from master's current /api/ namespace, which is exactly the
// defect class D-39 says must not block a site-class deploy) to carry the
// /v6.3.0-SNAPSHOT/ prefix, unconditionally — the same technique already
// used for the <<< @/../examples/ rewrite above, including its
// zero-residual assertion. Once every SNAPSHOT-originating absolute link
// is prefixed, the existing exactly-scoped regex exemption
// (/^\/v6\.3\.0-SNAPSHOT\//) in .vitepress/config.mts is sufficient on its
// own, and the unscoped isDeadLinkResolvableInSnapshot predicate this
// commit deletes there is no longer needed.
//
// Static assets (images, etc.) are deliberately NOT rewritten: they are
// served unversioned from docs/public/ (shared across every version), and
// prefixing e.g. /maven-plugin-1.png would point it at a per-version path
// that does not exist. The discriminator is VitePress's own convention —
// page routes are extensionless clean URLs, asset paths have a file
// extension in their last path segment — verified against the real
// injected tree (03-01-SUMMARY.md Gap Closure): of 27 unique absolute
// body-link targets across all 56 alpha pages, exactly 1
// (/maven-plugin-1.png) has an extension and is the only image reference
// among them.
//
// The version segment goes AFTER the locale segment, because that is the shape
// the site serves: /zh/v6.3.0-SNAPSHOT/guide/... , not /v6.3.0-SNAPSHOT/zh/... .
// It was the other way round while locale.zh.mts carried `link: '/zh/'`, which
// stopped @viteplus/versions from recognising `zh` as a language and left the
// locale segment stranded inside the path. Prefixing blindly now produces a URL
// the site does not serve, so both the guard and the rewrite have to know where
// the locale segment is.
const LOCALE_SEGMENTS = ['zh'];

function splitLocale(urlPath) {
  const segs = urlPath.split('/'); // leading '' from the leading slash
  return LOCALE_SEGMENTS.includes(segs[1])
    ? { locale: `/${segs[1]}`, rest: `/${segs.slice(2).join('/')}` }
    : { locale: '', rest: urlPath };
}

function shouldRewriteAbsolutePath(urlPath) {
  const prefixed = `/${SNAPSHOT_VERSION}`;
  const { rest } = splitLocale(urlPath);
  // Check after stripping the locale, so /zh/v6.3.0-SNAPSHOT/x counts as
  // already prefixed just like /v6.3.0-SNAPSHOT/x does.
  if (rest === prefixed || rest.startsWith(`${prefixed}/`)) return false; // already prefixed — avoid double-prefixing
  const withoutFragment = urlPath.split(/[?#]/)[0];
  const lastSegment = withoutFragment.split('/').pop() ?? '';
  if (lastSegment.includes('.')) return false; // has a file extension — a static asset served unversioned from docs/public/, not a page
  return true;
}

function rewriteAbsolutePath(urlPath) {
  const { locale, rest } = splitLocale(urlPath);
  return `${locale}/${SNAPSHOT_VERSION}${rest}`;
}

// Two link forms are rewritten: standard markdown inline links/images
// (`[text](/path)`, `![alt](/path)`) and raw HTML anchor hrefs
// (`href="/path"`) — the latter is reachable because this site's
// markdown-it instance runs with VitePress's default html: true
// (node_modules/vitepress/dist/node/chunk-D3CUZ4fa.js:
// `MarkdownIt({ html: true, ... })`), so alpha content is not restricted
// to markdown-only syntax even though it happens to use only markdown
// syntax today (verified below). Reference-style link definitions
// (`[label]: /path`) are NOT handled — verified zero occurrences across
// the real injected tree (03-01-SUMMARY.md Gap Closure); if alpha ever
// starts using that form, findUnprefixedAbsoluteLinks below will still
// flag the target as a positive match for the residual assertion below
// only for the markdown-inline/href forms it inspects, so a
// reference-style-only link would silently NOT be caught by that
// assertion — this is a disclosed, unaddressed gap, not a claimed-fixed
// one.
function findAbsoluteLinkMatches(content) {
  const matches = [];
  for (const m of content.matchAll(/!?\[[^\]]*\]\((\/[^)\s]*)/g)) matches.push(m);
  for (const m of content.matchAll(/href=(["'])(\/[^"']*)/g)) {
    // Normalize to the same [full, urlPath] shape as the markdown-link
    // matches above (group 1 there, group 2 here) so callers don't need
    // to know which pattern produced a given match.
    matches.push({ 0: m[0], 1: m[2], index: m.index });
  }
  return matches;
}

function findUnprefixedAbsoluteLinks(content) {
  return findAbsoluteLinkMatches(content)
    .map((m) => m[1])
    .filter((urlPath) => shouldRewriteAbsolutePath(urlPath));
}

// Control query, run once before trusting the detector on real content —
// verification_discipline: a negative result from an unproven detector is
// worthless (03-01-SUMMARY.md's own dead-link grep incident is exactly
// this failure mode). This MUST find exactly one match; if it doesn't, the
// detector itself is broken and the zero-residual assertion below cannot
// be trusted either way.
const controlProbeMatches = findUnprefixedAbsoluteLinks(
  `[control probe](/this-should-be-flagged)\n<a href="/this-too">also flagged</a>\n[already prefixed](/${SNAPSHOT_VERSION}/x)\n[already prefixed, zh](/zh/${SNAPSHOT_VERSION}/x)\n![asset](/pic.png)\n`
);
if (controlProbeMatches.length !== 2) {
  fail(
    `internal error: unprefixed-absolute-link detector failed its own control query ` +
    `(expected 2 matches — one markdown link, one href — got ${controlProbeMatches.length}: ${JSON.stringify(controlProbeMatches)}); ` +
    `refusing to trust its zero-residual result on real content`
  );
}

let bodyLinkRewriteCount = 0;
for (const file of mdFiles) {
  const content = readFileSync(file, 'utf-8');
  let rewrittenContent = content.replace(/(!?\[[^\]]*\]\()(\/[^)\s]*)/g, (whole, prefix, urlPath) => {
    if (!shouldRewriteAbsolutePath(urlPath)) return whole;
    bodyLinkRewriteCount += 1;
    return prefix + rewriteAbsolutePath(urlPath);
  });
  rewrittenContent = rewrittenContent.replace(/href=(["'])(\/[^"']*)/g, (whole, quote, urlPath) => {
    if (!shouldRewriteAbsolutePath(urlPath)) return whole;
    bodyLinkRewriteCount += 1;
    return `href=${quote}${rewriteAbsolutePath(urlPath)}`;
  });
  if (rewrittenContent !== content) writeFileSync(file, rewrittenContent);
}

// Zero-residual assertion (control query already proven above): no
// rewritable absolute body link may remain unprefixed after the pass.
const unprefixedResidual = [];
for (const file of mdFiles) {
  const content = readFileSync(file, 'utf-8');
  const found = findUnprefixedAbsoluteLinks(content);
  if (found.length > 0) unprefixedResidual.push(`${file}: ${found.join(', ')}`);
}
if (unprefixedResidual.length > 0) {
  fail(
    `unprefixed absolute body link(s) found after rewrite — the dead-link exemption ` +
    `in .vitepress/config.mts relies on every SNAPSHOT-originating absolute link ` +
    `carrying a /${SNAPSHOT_VERSION}/ prefix:\n${unprefixedResidual.join('\n')}`
  );
}

// No-double-prefix assertion, same control-then-real-query discipline as
// above: a literal "/v6.3.0-SNAPSHOT/v6.3.0-SNAPSHOT/" substring can only
// appear if a link that was already prefixed got prefixed again.
const DOUBLE_PREFIX = `/${SNAPSHOT_VERSION}/${SNAPSHOT_VERSION}/`;
const doublePrefixControlContent = `[x](${DOUBLE_PREFIX}y)`;
if (!doublePrefixControlContent.includes(DOUBLE_PREFIX)) {
  fail('internal error: double-prefix control query does not contain its own probe string');
}
const doublePrefixed = [];
for (const file of mdFiles) {
  const content = readFileSync(file, 'utf-8');
  if (content.includes(DOUBLE_PREFIX)) doublePrefixed.push(file);
}
if (doublePrefixed.length > 0) {
  fail(`double-prefixed absolute link(s) ("${DOUBLE_PREFIX}") found after rewrite in: ${doublePrefixed.join(', ')}`);
}

// ── 6. Frontmatter metadata: alphaCommit / alphaInjectedAt / noindex head ──
// D-43 requires the injected commit and injection time to stay inside the
// SNAPSHOT tree itself — the visible timestamp on the entry pages (step 7)
// is the only reader-visible signal if the nightly cron silently stops
// working. D-48 requires every SNAPSHOT page to carry robots noindex;
// RESEARCH already verified with a real build that frontmatter `head`
// renders into the dist HTML for docs/archive/ pages, so this writes that
// field rather than standing up an unverified docs/public/_headers rule.
//
// alphaInjectedAt/injectedAt (step 8) must be byte-identical across every
// file from a single run, so it is computed exactly once here, not per-file
// or re-read from the JSON later.
const INJECTED_AT = new Date().toISOString();

// Splits `---\n<frontmatter>\n---\n<rest>` without a full YAML parser: this
// repo's frontmatter blocks are simple flat/nested-mapping YAML (see
// RESEARCH's noindex example), and every write below only ever appends new
// top-level keys or a new item under an existing `head:` sequence — it never
// needs to understand or re-serialize a value it didn't write itself.
function parseFrontmatter(content) {
  const match = content.match(/^---\r?\n([\s\S]*?)\r?\n---\r?\n?/);
  if (!match) return null;
  return { raw: match[0], body: match[1], rest: content.slice(match[0].length) };
}

function withInjectedFrontmatter(content, commitSha, injectedAt) {
  const parsed = parseFrontmatter(content);
  const fmLines = parsed ? parsed.body.split(/\r?\n/) : [];
  const rest = parsed ? parsed.rest : content;

  // If this page already declares its own `head:` sequence, append the
  // noindex item to it instead of adding a second `head:` key (which would
  // make the later key win and silently drop whatever the page's own head
  // entries were meant to do) — a top-level YAML key is any line with zero
  // leading whitespace, so the sequence's end is the next such line.
  const noindexItem = ['  - - meta', '    - name: robots', '      content: noindex'];
  const headLineIndex = fmLines.findIndex((line) => /^head:\s*$/.test(line));
  if (headLineIndex === -1) {
    fmLines.push('head:', ...noindexItem);
  } else {
    let insertAt = fmLines.length;
    for (let i = headLineIndex + 1; i < fmLines.length; i++) {
      if (/^\S/.test(fmLines[i])) {
        insertAt = i;
        break;
      }
    }
    fmLines.splice(insertAt, 0, ...noindexItem);
  }

  fmLines.push(`alphaCommit: ${commitSha}`, `alphaInjectedAt: "${injectedAt}"`);
  return `---\n${fmLines.join('\n')}\n---\n${rest}`;
}

let frontmatterProcessedCount = 0;
for (const file of mdFiles) {
  const content = readFileSync(file, 'utf-8');
  writeFileSync(file, withInjectedFrontmatter(content, commitSha, INJECTED_AT));
  frontmatterProcessedCount += 1;
}

// ── 8. docs/public/snapshot-status.json ─────────────────────────────────────
// docs/public/ is copied verbatim to the deployed site root (docs/public/
// _redirects is the existing live proof of that path), so this becomes
// https://dev.ultikits.com/snapshot-status.json. The nightly workflow skips
// a rebuild only if both commits match and the deployed bundle is real.
mkdirSync('docs/public', { recursive: true });
const snapshotStatus = {
  commit: commitSha,
  ref: ALPHA_COMMIT || ALPHA_REF,
  version: SNAPSHOT_VERSION,
  // The nightly workflow compares this with the framework main sha it
  // resolves, so a framework version bump redeploys even when docs alpha
  // has not moved.
  frameworkCommit: framework.sha,
  frameworkBundle,
  injectedAt: INJECTED_AT,
  generator: 'scripts/inject-alpha.mjs',
};
writeFileSync(
  path.join('docs', 'public', 'snapshot-status.json'),
  `${JSON.stringify(snapshotStatus, null, 2)}\n`
);

// ── 8b. 注入页里的客户端脚本：可见性清单 ─────────────────────────────────
// 注入的 markdown 原样进入一个 html: true 的 VitePress 构建，因此它里面的 HTML 与
// Vue 脚本会在生产站的 origin 下真实执行。这不是理论问题：当前就有四个页面带
// <script setup>，那是 VitePress 的正常用法，master 自己也在用。
//
// 本段不做净化——净化会误伤那四个合法用法，而把它们加进白名单则白名单本身成为
// 绕过点。它只把「静默」变成「可见」：实际含 <script 的页面集合与
// scripts/alpha-script-pages.txt 不一致时，构建红并逐条列出差异，由人确认。
//
// 放在注入脚本里而不是某个 CI 步骤里，是为了让本地 build:with-alpha 与 Cloudflare
// 的生产构建都走这一关——CI 只是其中一条路径。
const SCRIPT_ALLOWLIST_FILE = path.join('scripts', 'alpha-script-pages.txt');
const allowedScriptPages = new Set(
  readFileSync(SCRIPT_ALLOWLIST_FILE, 'utf8')
    .split('\n')
    .map((line) => line.trim())
    .filter((line) => line !== '' && !line.startsWith('#'))
);
const actualScriptPages = new Set(
  mdFiles
    .filter((file) => readFileSync(file, 'utf8').includes('<script'))
    .map((file) => path.relative(ARCHIVE_DEST, file).split(path.sep).join('/'))
);
const scriptAdded = [...actualScriptPages].filter((p) => !allowedScriptPages.has(p)).sort();
const scriptRemoved = [...allowedScriptPages].filter((p) => !actualScriptPages.has(p)).sort();
if (scriptAdded.length > 0 || scriptRemoved.length > 0) {
  const lines = [
    `inject-alpha: 注入页里含 <script 的集合与 ${SCRIPT_ALLOWLIST_FILE} 不一致。`,
    '  这份清单不判断脚本是否有害，只保证它的增减被人看见一次。确认过之后手动改那份文件。',
  ];
  for (const p of scriptAdded) lines.push(`  多出（清单里没有，注入内容里有）: ${p}`);
  for (const p of scriptRemoved) lines.push(`  少了（清单里有，注入内容里没有）: ${p}`);
  console.error(lines.join('\n'));
  process.exit(1);
}

// ── 9. Summary ───────────────────────────────────────────────────────────
const javaFileCount = (function countJava(dir) {
  let count = 0;
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) count += countJava(full);
    else if (entry.name.endsWith('.java')) count += 1;
  }
  return count;
})(EXAMPLES_DEST);

console.log(
  `inject-alpha: injected ${mdFiles.length} md files, ${javaFileCount} java files, ` +
  `rewrote ${replacedCount} snippet reference(s) across ${touchedFiles} file(s), ` +
  `rewrote ${bodyLinkRewriteCount} absolute body link(s), ` +
  `frontmatter metadata on ${frontmatterProcessedCount} file(s), ` +
  `commit ${commitSha.slice(0, 7)}, label ${SNAPSHOT_VERSION} (${framework.repo}@${framework.sha.slice(0, 7)}), ` +
  `framework bundle: ${frameworkBundle}, snapshot-status.json written`
);
