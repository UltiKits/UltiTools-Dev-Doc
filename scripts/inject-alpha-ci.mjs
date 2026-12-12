import { spawnSync } from 'node:child_process';
import { appendFileSync } from 'node:fs';

const result = spawnSync(process.execPath, ['scripts/inject-alpha.mjs'], {
  encoding: 'utf8',
  stdio: ['inherit', 'inherit', 'pipe'],
});

const release = result.status === 1 && process.env.GITHUB_EVENT_NAME === 'pull_request'
  ? /^inject-alpha: UltiKits\/UltiTools-Reborn@main pom version is "(\d+\.\d+\.\d+)", not X\.Y\.Z-SNAPSHOT\. The framework is between a release commit and its next -SNAPSHOT bump; refusing to invent a label\.$/m.exec(result.stderr)
  : null;

if (release) {
  console.log(`::notice::Framework ${release[1]} is a release version; building without SNAPSHOT injection.`);
} else {
  process.stderr.write(result.stderr ?? '');
  if (result.error) throw result.error;
  if (result.status !== 0) process.exit(result.status ?? 1);
}

appendFileSync(process.env.GITHUB_OUTPUT, `injected=${!release}\n`);
