<script setup lang="ts">
import { useLayout } from 'vitepress/theme'
import { computed, ref, watch } from 'vue'
import { useEventListener } from '@vueuse/core'
import ShellIcon from './ShellIcon.vue'

const props = defineProps<{ mobile?: boolean, zh: boolean }>()
const { headers } = useLayout()
const entries = computed(() => headers.value.flatMap(h => [h, ...h.children]).filter(h => h.level <= 3))
const active = ref('')
// Update a shareable fragment only while the reader scrolls. A router scroll
// (including Back and Forward) must keep the requested fragment, even if the
// heading is too near the bottom to reach the top of the viewport.
let reading = false
const panel = ref<HTMLElement>()
const dropdown = ref<HTMLDetailsElement>()

function fitDropdown() {
  const menu = dropdown.value
  if (menu?.open) {
    const available = window.innerHeight - menu.getBoundingClientRect().bottom - 8
    menu.style.setProperty('--available', available + 'px')
  }
}

function update() {
  if (!entries.value.length) return
  const top = parseFloat(getComputedStyle(document.documentElement).scrollPaddingTop)
  const current = entries.value.findLast(h => h.element.getBoundingClientRect().top <= top + 2)
  const link = current?.link ?? ''
  if (link !== active.value && reading && link) history.replaceState(history.state, '', link)
  active.value = link
}

if (props.mobile) {
  useEventListener('resize', fitDropdown)
} else {
  // Only one instance tracks the article, including at narrow widths.
  useEventListener('wheel', () => { reading = true }, { passive: true })
  useEventListener('touchmove', () => { reading = true }, { passive: true })
  useEventListener('keydown', e => {
    reading = ['ArrowUp', 'ArrowDown', 'PageUp', 'PageDown', ' ', 'Home', 'End'].includes(e.key)
  })
  useEventListener('click', () => { reading = false })
  useEventListener('popstate', () => { reading = false })
  useEventListener('hashchange', () => { reading = false })
  useEventListener('scroll', update, { passive: true })
  useEventListener('resize', update)
  watch(entries, update, { flush: 'post' })
}
watch(active, () => {
  const link = panel.value?.querySelector('[aria-current]')
  if (!link || !panel.value) return
  const bounds = link.getBoundingClientRect()
  const parent = panel.value.getBoundingClientRect()
  if (bounds.top < parent.top || bounds.bottom > parent.bottom)
    panel.value.scrollTop += bounds.top - parent.top - parent.height / 2
}, { flush: 'post' })
</script>

<template>
  <details v-if="mobile && entries.length" ref="dropdown" class="shell-fly local-outline" @toggle="fitDropdown">
    <summary><ShellIcon name="toc" />{{ zh ? '本页目录' : 'On this page' }}<ShellIcon name="down" /></summary>
    <div class="items">
      <a v-for="entry in entries" :key="entry.link" class="outline-link" :class="{ sub: entry.level === 3 }"
        :href="entry.link"><bdi>{{ entry.title }}</bdi></a>
    </div>
  </details>
  <aside v-else-if="!mobile && entries.length" ref="panel" class="toc">
    <strong><ShellIcon name="toc" />{{ zh ? '本页目录' : 'On this page' }}</strong>
    <nav :aria-label="zh ? '本页目录' : 'On this page'">
      <a v-for="entry in entries" :key="entry.link" :class="{ sub: entry.level === 3 }"
        :href="entry.link" :aria-current="entry.link === active ? 'location' : undefined">{{ entry.title }}</a>
    </nav>
    <a class="to-start" href="#VPContent"><ShellIcon name="up" />{{ zh ? '回到顶部' : 'Back to top' }}</a>
  </aside>
</template>
