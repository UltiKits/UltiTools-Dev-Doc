// Completes the history of a shallow clone before the site is built.
//
// Cloudflare Pages clones only the commit it builds. In such a clone Git
// attributes every file to that one commit, so every page would claim to have
// been updated at deploy time. .vitepress/config/page-history.mts reads the
// dates and shows none while the clone is still shallow, so a failure here
// costs the dates, never the build.
//
// A complete clone is left untouched. GitHub Actions checkouts are shallow too,
// but nothing there depends on the dates, so they are not made to download it.

import { spawnSync } from 'node:child_process';

function git(args, timeout) {
  const result = spawnSync('git', args, {
    encoding: 'utf8',
    timeout,
    stdio: ['ignore', 'pipe', 'pipe'],
    env: { ...process.env, GIT_TERMINAL_PROMPT: '0' },
  });
  return { ok: result.status === 0, out: (result.stdout ?? '').trim(), error: result.error?.code ?? `exit ${result.status}` };
}

const isShallow = () => git(['rev-parse', '--is-shallow-repository']).out === 'true';

if (isShallow()) {
  if (process.env.GITHUB_ACTIONS === 'true') {
    console.log('restore-git-history: shallow checkout on GitHub Actions; pages will show no update date');
  } else {
    const startedAt = Date.now();
    // Only the history of the commit being built, and no tags. Git's own error
    // text is not printed: it can repeat a remote URL that carries credentials.
    const fetched = git(['fetch', '--quiet', '--unshallow', '--no-tags', 'origin', git(['rev-parse', 'HEAD']).out], 60_000);
    if (isShallow()) {
      console.warn(`restore-git-history: could not complete the history (${fetched.error}); pages will show no update date`);
    } else {
      console.log(`restore-git-history: completed the history in ${Date.now() - startedAt} ms`);
    }
  }
}
