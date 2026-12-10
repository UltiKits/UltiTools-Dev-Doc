import assert from 'node:assert/strict';
import { globSync, readFileSync } from 'node:fs';
import { test } from 'node:test';

for (const locale of ['', 'zh_']) {
  test(`rendered ${locale || 'en'} error outline is limited to code headings`, () => {
    const files = globSync(`.vitepress/dist/assets/${locale}guide_reference_errors.md.*.lean.js`);
    assert.equal(files.length, 1);
    const metadata = readFileSync(files[0], 'utf8');
    assert.match(metadata, /"frontmatter":\{[^}]*"outline":\[2,2\]/);
  });
}
