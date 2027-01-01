import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import { runInNewContext } from 'node:vm'
import { transformSync } from 'esbuild'

const theme = file => readFileSync(new URL('../.vitepress/theme/' + file, import.meta.url), 'utf8')

// On the production host the address has no .html suffix even though the
// router path has one. Exercise the scroll handler without a matching path.
test('manual scrolling preserves router state and shares the active heading', () => {
  const source = theme('components/ArticleOutline.vue').match(/function update\(\) \{[\s\S]*?\n\}/)[0]
  const state = { scrollPosition: 123 }
  const writes = []
  const scope = {
    panel: { value: { clientHeight: 900 } }, document: {}, getComputedStyle: () => ({ scrollPaddingTop: '88px' }),
    history: { state, replaceState: (...args) => writes.push(args) }, active: { value: '' },
    entries: { value: [89, 250].map(top => ({ link: '#' + top, element: { getBoundingClientRect: () => ({ top }) } })) },
    reading: false
  }
  runInNewContext(source + '\nupdate()', scope)
  assert.equal(scope.active.value, '#89')
  assert.deepEqual(writes, [])
  scope.reading = true
  scope.active.value = ''
  runInNewContext('update()', scope)
  assert.deepEqual(writes, [[state, '', '#89']])
})

test('moved headings use the requested id and replace only a still-current entry', () => {
  const source = theme('Layout.vue').match(/function followMovedAnchor\(.*?\) \{[\s\S]*?\n\}/)[0]
  const calls = []
  class Link {
    href = '/new.html#section'
    isConnected = true
    matches(selector) { return selector === '.moved-anchor' }
  }
  const route = { hash: '#旧.章节' }
  const scope = {
    HTMLAnchorElement: Link, document: { getElementById: id => id === '旧.章节' ? new Link() : null },
    route, router: { go: (href, options) => calls.push([href, options.replace]) },
    requestAnimationFrame: callback => { scope.frame = callback }
  }
  runInNewContext(transformSync(source, { loader: 'ts' }).code + '\nfollowMovedAnchor(route.hash)', scope)
  scope.frame()
  route.hash = '#other'
  scope.frame()
  assert.deepEqual(calls, [['/new.html#section', true]])
})
