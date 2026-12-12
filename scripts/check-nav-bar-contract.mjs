#!/usr/bin/env node
// 导航栏契约的构建产物断言。跑在 build 之后，只读 .vitepress/dist。
//
// ── 为什么需要它 ────────────────────────────────────────────────────────────
// 主题对导航栏的几条样式是贴着上游 DOM 写的：搜索按钮的底色认 VPNavBarSearch-
// Button 这个类名，版本切换器认 .content-body 的第一个子节点，标题宽度认
// .VPNavBar.has-sidebar .title 上那条 min-width。上游改名或换结构时 CSS 不会
// 报错，只是命中不到任何元素——页面上退回旧外观，而构建、类型检查、双语文案
// 全绿。2026-11-14 的 VitePress 2 升级就是这样：那次 PR 只改了 4 个 import，
// 1.x 的 .DocSearch-Button 与 272px 标题列原样留在样式表里，搜索框和版本切换器
// 在发布之后一直是旧行为，直到有读者看出来。
//
// 本脚本把那条静默路径变成一次构建失败：样式表里的类名必须与产物 HTML 里的
// 类名一致，切换器必须真的落在 .content-body 开头。
//
// ── 它能抓什么、抓不到什么 ──────────────────────────────────────────────────
// 能抓：上游改了类名（搜索按钮）、改了插槽位置或导航栏结构（切换器）、主题里
//       那条 min-width 覆盖被删掉、上游给标题列加约束的那条规则被改写。
// 抓不到：布局本身。标题列宽是 CSS 层叠加 flex 解出来的，静态扫描看不到；上游
//       若在保留下来的规则上再加一条宽度约束，这里仍然是绿的。那类改动只能靠
//       升级时按 Layout.vue 注释里的实测数字重新量一次。所以本脚本通过只说明
//       上面「能抓」那几件事没有发生。
//
// ── 每次运行都先证明自己会红 ────────────────────────────────────────────────
// 脚本先拿本次产物做四次变异（改类名、删覆盖、删上游约束、挪走切换器），确认
// 每条断言在变异输入上都会失败，再对真实产物跑同一组断言。变异若无效果（比如
// 断言被改成永远成立的空壳，或者产物里已经没有待变异的字符串），脚本以 2 退出。
// 一个只会绿的检查和一个红不起来的检查一样没用。

import assert from 'node:assert/strict'
import { readFile, readdir } from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const root = fileURLToPath(new URL('../', import.meta.url))
const dist = path.resolve(root, process.argv[2] || '.vitepress/dist')

// 三个代表性页面：首页（无侧栏）、英文文档页、中文文档页。
const PAGE_PATHS = ['index.html', 'guide/introduction.html', 'zh/guide/introduction.html']

async function loadDist() {
  const styleBundles = (await readdir(path.join(dist, 'assets'))).filter((name) => /^style\..+\.css$/.test(name))
  assert.equal(styleBundles.length, 1, `期望恰好一个样式包，实际 ${styleBundles.length} 个：${styleBundles.join(', ')}`)
  const css = await readFile(path.join(dist, 'assets', styleBundles[0]), 'utf8')
  const pages = {}
  for (const page of PAGE_PATHS) pages[page] = await readFile(path.join(dist, page), 'utf8')
  return { css, pages, styleBundle: styleBundles[0] }
}

// 返回失败原因数组；空数组表示全部通过。
function findFailures({ css, pages, styleBundle }) {
  const failures = []

  // 正对照：读到的必须是主题自己的样式包，否则下面所有「样式表里有没有」都不可信。
  if (!css.includes('.nav-action-divider')) {
    failures.push(`${styleBundle} 里没有主题的 .nav-action-divider，读到的不是主题样式包`)
    return failures
  }

  // 搜索按钮：主题铺底的类名必须就是产物 HTML 里按钮的类名。
  const searchRule = css.match(/\.VPNavBar \.VPNavBarSearch \.([A-Za-z][\w-]*)[^{]*\{[^}]*background-color:var\(--vp-c-default-soft\)/)
  if (!searchRule) {
    failures.push('样式表里没有给导航栏搜索按钮铺 --vp-c-default-soft 的规则（Layout.vue 的搜索按钮底色）')
  }
  const searchClass = searchRule?.[1]

  // 标题覆盖必须在：min-width:0 是标题收成内容宽度的开关。
  if (!/\.VPNavBar\.has-sidebar \.container>\.title\{[^}]*min-width:0!important/.test(css)) {
    failures.push('样式表里没有 .VPNavBar.has-sidebar .container>.title 的 min-width:0 覆盖（Layout.vue 里有侧栏时的标题宽度）')
  }

  // 上游约束的绊线：上面那条覆盖针对的就是这条 240px 的保留列。它被改写或删掉，
  // 说明上游的导航栏布局动过，Layout.vue 注释里那组实测数字需要重新量一次，
  // 而不是让脚本替人判断「还对不对」。
  if (!css.includes('min-width:calc(var(--vp-sidebar-width) - 2rem)')) {
    failures.push(
      '上游不再给 .VPNavBar.has-sidebar .title 锁 min-width:calc(var(--vp-sidebar-width) - 2rem)：' +
        '导航栏布局变了，按 Layout.vue 的注释重新量 960px 以上的标题与切换器位置，再决定这条覆盖怎么改'
    )
  }

  const searchClassRe = searchClass ? new RegExp(`class="[^"]*\\b${searchClass}\\b`) : null

  for (const [page, html] of Object.entries(pages)) {
    const navStart = html.indexOf('class="VPNavBar')
    const navEnd = html.indexOf('<div class="VPContent')
    if (!(navStart >= 0 && navEnd > navStart)) {
      failures.push(`${page}: 找不到 VPNavBar 区块，导航栏契约无从断言`)
      continue
    }

    const nav = html.slice(navStart, navEnd)
    const bodyAt = nav.indexOf('class="content-body')
    const searchAt = nav.search(/class="VPNavBarSearch\b/)
    const switcherAt = nav.search(/class="[^"]*\bnav-version-switcher\b/)

    if (bodyAt < 0) failures.push(`${page}: 导航栏里没有 .content-body`)
    else if (!(searchAt > bodyAt)) failures.push(`${page}: .content-body 里没有搜索按钮的容器`)
    else {
      if (!(switcherAt > bodyAt && switcherAt < searchAt)) {
        failures.push(`${page}: 版本切换器不在 nav-bar-content-before 的位置（应在 .content-body 开头、搜索按钮之前）`)
      }
      if (searchClassRe && !searchClassRe.test(nav)) {
        failures.push(`${page}: 导航栏里没有 .${searchClass}，主题的搜索按钮底色规则命中不到任何元素`)
      }
    }
  }

  return failures
}

// ── 变异自检 ────────────────────────────────────────────────────────────────
// 每条变异只改一处，且必须真的改到东西；改不到说明这条断言已经无从验证。
// 返回 null 表示这条变异无从施加，由调用方按「自检失败」处理。
const mutations = [
  {
    name: '搜索按钮类名换成 1.x 的 .DocSearch-Button',
    mutate(input) {
      const css = input.css.replaceAll('VPNavBarSearchButton', 'DocSearch-Button')
      return css === input.css ? null : { ...input, css }
    },
  },
  {
    name: '删掉标题的 min-width:0 覆盖',
    mutate(input) {
      const css = input.css.replaceAll('min-width:0!important', '')
      return css === input.css ? null : { ...input, css }
    },
  },
  {
    name: '删掉上游的 240px 保留列',
    mutate(input) {
      const css = input.css.replaceAll('min-width:calc(var(--vp-sidebar-width) - 2rem)', '')
      return css === input.css ? null : { ...input, css }
    },
  },
  {
    name: '把版本切换器从导航栏挪走',
    mutate(input) {
      const pages = Object.fromEntries(
        Object.entries(input.pages).map(([page, html]) => [page, html.replaceAll('nav-version-switcher', 'detached-version-switcher')])
      )
      const changed = Object.keys(pages).some((page) => pages[page] !== input.pages[page])
      return changed ? { ...input, pages } : null
    },
  },
]

const input = await loadDist()

for (const mutation of mutations) {
  const mutated = mutation.mutate(input)
  if (mutated === null) {
    console.error(`自检失败：「${mutation.name}」在本次产物上无从施加，该断言已无法验证`)
    process.exit(2)
  }
  if (findFailures(mutated).length === 0) {
    console.error(`自检失败：「${mutation.name}」之后断言仍然全绿，这条检查没有牙`)
    process.exit(2)
  }
}

const failures = findFailures(input)
if (failures.length > 0) {
  for (const failure of failures) console.error(`FAIL  ${failure}`)
  process.exit(1)
}

console.log(
  'PASS: 3 个页面的导航栏结构一致；搜索按钮类名与样式表一致；版本切换器位于 .content-body 开头；' +
    '标题 min-width 覆盖与上游保留列都在（4 条变异自检均已确认会红）'
)
