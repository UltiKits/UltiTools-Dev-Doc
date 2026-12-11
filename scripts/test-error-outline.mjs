import assert from 'node:assert/strict';
import { globSync, readFileSync } from 'node:fs';
import { test } from 'node:test';
import { parseAst } from 'rollup/parseAst';

function assertOutline(metadata) {
  const { body } = parseAst(metadata);
  const pageExport = body.flatMap((statement) => statement.specifiers ?? [])
    .find((specifier) => specifier.exported?.name === '__pageData');
  const declarations = body.flatMap((statement) => (statement.declaration ?? statement).declarations ?? []);
  const initializer = declarations.find(({ id }) => id.name === (pageExport?.local?.name ?? '__pageData'))?.init;
  assert.equal(initializer?.callee?.object?.name, 'JSON');
  assert.equal(initializer.callee.property.name, 'parse');
  const argument = initializer.arguments[0];
  const json = argument.type === 'TemplateLiteral' && argument.expressions.length === 0
    ? argument.quasis[0].value.cooked
    : argument.value;
  assert.equal(typeof json, 'string');
  assert.deepEqual(JSON.parse(json).frontmatter.outline, [2, 2]);
}

test('accepts an outline after a nested frontmatter property', () => {
  const metadata = `const page = JSON.parse('{"relativePath":"guide/reference/errors.md","frontmatter":{"head":{"nested":true},"outline":[2,2]}}'); export {page as __pageData};`;
  assertOutline(metadata);
  assert.throws(() => assertOutline(metadata.replace('"outline":[2,2]', '"outline":[2,3]')));
});

for (const locale of ['', 'zh_']) {
  test(`rendered ${locale || 'en'} error outline is limited to code headings`, () => {
    const files = globSync(`.vitepress/dist/assets/${locale}guide_reference_errors.md.*.lean.js`);
    assert.equal(files.length, 1);
    const metadata = readFileSync(files[0], 'utf8');
    assertOutline(metadata);
  });
}
