import assert from 'node:assert/strict';
import { test } from 'node:test';
import { classifyPage, renderBundle } from './generate-llms-per-version.mjs';

const current = 'v7.0.0';
const archived = ['v6.5.0', 'v7.1.0-SNAPSHOT'];

for (const [route, version, locale] of [
  ['/index.md', current, ''],
  ['/guide/introduction.md', current, ''],
  ['/zh.md', current, '/zh'],
  ['/zh/guide/introduction.md', current, '/zh'],
  ['/v6.5.0.md', 'v6.5.0', ''],
  ['/zh/v6.5.0.md', 'v6.5.0', '/zh'],
  ['/v6.5.0/guide/introduction.md', 'v6.5.0', ''],
  ['/zh/v7.1.0-SNAPSHOT/guide/introduction.md', 'v7.1.0-SNAPSHOT', '/zh'],
  ['/guide/release-notes/v6.5.0.md', current, ''],
]) {
  test(`classifies ${route}`, () => {
    assert.deepEqual(classifyPage(route, current, archived), { version, locale });
  });
}

test('renders page titles with actual Markdown URLs and keeps each page body', () => {
  const entries = [
    { title: 'Start [here]', route: '/guide/start.md', markdown: '# Start\n\nHello\n' },
    { title: 'Next', route: '/guide/next.md', markdown: '# Next\n\n```java\nexample();\n```\n' },
  ];
  assert.deepEqual(renderBundle('v7.0.0', { section: 'Pages' }, entries), {
    index: '# v7.0.0\n\n## Pages\n\n- [Start \\[here\\]](https://dev.ultikits.com/guide/start.md)\n- [Next](https://dev.ultikits.com/guide/next.md)\n',
    full: '<!-- Page: /guide/start.md -->\n\n# Start\n\nHello\n\n<!-- Page: /guide/next.md -->\n\n# Next\n\n```java\nexample();\n```\n',
  });
});
