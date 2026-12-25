import assert from 'node:assert/strict';
import { execFileSync, spawn } from 'node:child_process';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { createServer } from 'node:http';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';

const script = fileURLToPath(new URL('./check-pages-build-command.sh', import.meta.url));

// The real curl runs against a local server in place of raw.githubusercontent.com.
async function check(t, alphaStatus) {
  const bin = mkdtempSync(path.join(tmpdir(), 'pages-command-'));
  let alphaRequests = 0;
  const server = createServer((request, response) => {
    if (request.url !== '/raw.githubusercontent.com/owner/repo/alpha/package.json') return response.writeHead(404).end();
    alphaRequests += 1;
    const status = alphaStatus(alphaRequests);
    response.writeHead(status).end(status === 200 ? '{"scripts":{"build:with-alpha":"x"}}' : 'unavailable');
  });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  t.after(() => { server.close(); rmSync(bin, { recursive: true, force: true }); });
  const curl = execFileSync('which', ['curl'], { encoding: 'utf8' }).trim();
  writeFileSync(path.join(bin, 'curl'), `#!/bin/bash
args=("\${@/#https:\\/\\//http://127.0.0.1:${server.address().port}/}")
exec ${curl} "\${args[@]}"
`, { mode: 0o755 });
  const child = spawn('bash', [script], {
    env: { ...process.env, PATH: `${bin}:${process.env.PATH}`, GITHUB_REPOSITORY: 'owner/repo', ALPHA_REF: 'alpha', NO_PROXY: '127.0.0.1' },
  });
  let output = '';
  child.stdout.on('data', (chunk) => { output += chunk; });
  child.stderr.on('data', (chunk) => { output += chunk; });
  const code = await new Promise((resolve) => child.on('close', resolve));
  return { code, output, alphaRequests };
}

test('a transient 503 on alpha is retried and the check passes', async (t) => {
  const result = await check(t, (n) => (n === 1 ? 503 : 200));
  assert.equal(result.code, 0, result.output);
  assert.equal(result.alphaRequests, 2);
});

test('a persistent 503 on alpha still fails the check', async (t) => {
  const result = await check(t, () => 503);
  assert.equal(result.code, 1, result.output);
  assert.ok(result.alphaRequests > 1, result.output);
  assert.match(result.output, /HTTP 503/);
});
