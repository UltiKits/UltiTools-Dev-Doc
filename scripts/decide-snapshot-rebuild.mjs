import { readFileSync } from 'node:fs';

const { ALPHA_SHA, FRAMEWORK_SHA, FORCE_INPUT } = process.env;
const body = readFileSync(0, 'utf8');
let deployed;
try {
  deployed = JSON.parse(body);
} catch {
  console.error('nightly-alpha: snapshot-status unreadable, triggering unconditionally');
}

const unchanged = Boolean(ALPHA_SHA && FRAMEWORK_SHA &&
  deployed?.commit === ALPHA_SHA && deployed?.frameworkCommit === FRAMEWORK_SHA);
const realBundle = deployed?.frameworkBundle === 'real';
const trigger = FORCE_INPUT === 'true' || !unchanged || !realBundle;
if (!trigger) {
  console.error(`nightly-alpha: alpha unchanged at ${ALPHA_SHA.slice(0, 7)} and framework unchanged at ${FRAMEWORK_SHA.slice(0, 7)} with a real framework bundle, skipping`);
} else if (unchanged && !realBundle) {
  console.error('nightly-alpha: deployed snapshot has placeholders or no confirmed framework bundle, rebuilding');
}
console.log(`trigger=${trigger}`);
