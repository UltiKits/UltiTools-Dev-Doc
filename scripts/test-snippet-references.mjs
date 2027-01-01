import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { test } from 'node:test';
import { missingSnippetFiles } from './snippet-references.mjs';

function missing(t, markdown) {
  const root = mkdtempSync(path.join(tmpdir(), 'snippet-references-'));
  t.after(() => rmSync(root, { recursive: true, force: true }));
  mkdirSync(path.join(root, 'examples-snapshot', 'src'), { recursive: true });
  writeFileSync(path.join(root, 'examples-snapshot', 'src', 'Shop.java'), 'class Shop {}\n');
  const page = path.join(root, 'page.md');
  writeFileSync(page, markdown);
  return missingSnippetFiles([page], 'examples-snapshot', root).map((line) => line.split(' -> ')[1]);
}

test('accepts a region, line numbers and a title after an existing file', (t) => {
  assert.deepEqual(missing(t, [
    '<<< @/../examples-snapshot/src/Shop.java',
    '<<< @/../examples-snapshot/src/Shop.java#buy',
    '<<< @/../examples-snapshot/src/Shop.java{1,3-4}',
    '<<< @/../examples-snapshot/src/Shop.java#buy{1 java:line-numbers} [Shop]',
    '<<< @/../examples-snapshot/src/Shop.java\r',
  ].join('\n')), []);
});

test('reports a file that does not exist, with and without a region', (t) => {
  assert.deepEqual(missing(t, [
    '<<< @/../examples-snapshot/src/Gone.java',
    '<<< @/../examples-snapshot/src/Lost.java#buy',
    '<<< @/../examples-archive/src/Other.java',
  ].join('\n')), ['examples-snapshot/src/Gone.java', 'examples-snapshot/src/Lost.java']);
});
