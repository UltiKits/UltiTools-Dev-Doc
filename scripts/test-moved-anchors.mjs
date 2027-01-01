import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';

const layout = readFileSync(new URL('../.vitepress/theme/Layout.vue', import.meta.url), 'utf8');

// The production host drops .html from the address and route.path keeps it, so
// on a page that was opened directly the two are never equal. A condition like
// that stops the address from following the reader, and reloading then goes
// back to the top. Local previews keep .html and do not show it.
test('the outline does not compare the address with route.path', () => {
  const outline = layout.match(/const updateActiveOutline = \(\) => \{[\s\S]*?\n\}\n/)?.[0];
  assert.ok(outline?.includes("history.replaceState(history.state, '', active)"));
  assert.doesNotMatch(outline, /pathname|route\.path/);
});

// The outline writes the current heading into location.hash while a page loads.
test('moved headings are looked up by the hash that was asked for', () => {
  const calls = [...layout.matchAll(/if \(followMovedAnchor\((.*)\)\) return/g)].map((m) => m[1]);
  assert.deepEqual(calls, ['new URL(e.newURL).hash', 'route.hash', 'window.location.hash']);
});
