<script setup lang="ts">
import { computed, onMounted, watch, ref } from 'vue'
import { useEventListener } from '@vueuse/core'
import { useData, useRoute, useRouter } from 'vitepress'
import { VPLink, useLayout } from 'vitepress/theme'
import { registerWatchers } from 'vitepress/dist/client/theme-default/composables/layout.js'
import { hasActiveLink } from 'vitepress/dist/client/theme-default/support/sidebar.js'
import VPDocFooter from 'vitepress/dist/client/theme-default/components/VPDocFooter.vue'
import VPHome from 'vitepress/dist/client/theme-default/components/VPHome.vue'
import { NolebaseHighlightTargetedHeading } from '@nolebase/vitepress-plugin-highlight-targeted-heading/client'
import RegisterRescueWorker from './components/RegisterRescueWorker.vue'
import VersionNoticeBar from './components/VersionNoticeBar.vue'
import SiteHeader from './components/SiteHeader.vue'
import SiteFooter from './components/SiteFooter.vue'
import ShellIcon from './components/ShellIcon.vue'
import GuideTree from './components/GuideTree.vue'
import ArticleOutline from './components/ArticleOutline.vue'
import { useLangs } from './composables/versioned-langs'
import './styles/tokens.css'
import './styles/shell.css'

const { lang, page, theme, frontmatter } = useData()
const zh = computed(() => lang.value.startsWith('zh'))
const { currentLang } = useLangs()
const router = useRouter()
const route = useRoute()
const pageStart = ref<HTMLElement>()
const rail = ref<HTMLElement>()
// Keep VitePress's version-aware sidebar, heading extraction and previous/next links.
registerWatchers({ closeSidebar: closeMenus })
const { sidebar, hasSidebar, isHome } = useLayout()
const group = computed(() => sidebar.value.find(item => hasActiveLink(page.value.relativePath, '', item, true)))
const icons = computed(() => sidebar.value.length === 9
  ? 'book box layers pulse ui tool send code history'.split(' ')
  : 'book box layers user pulse ui tool send server file code history'.split(' '))

function closeMenus(event?: Event) {
  document.querySelectorAll<HTMLDetailsElement>('.shell-fly[open]').forEach(menu => {
    if (event?.type !== 'keydown' && event?.target instanceof Element && menu.contains(event.target) &&
        (event.type !== 'click' || !event.target.closest('a'))) return
    menu.open = false
    if (event?.type === 'keydown') menu.querySelector('summary')?.focus()
  })
}

useEventListener('click', closeMenus)
useEventListener('focusin', closeMenus)
useEventListener('keydown', event => {
  if (event.key === 'Escape') closeMenus(event)
})

function showCurrentLink() {
  const link = rail.value?.querySelector('[aria-current]')
  if (!rail.value || !link) return
  const top = link.getBoundingClientRect().top - rail.value.getBoundingClientRect().top
  if (top < 0 || top + link.clientHeight > rail.value.clientHeight)
    rail.value.scrollTop += top - rail.value.clientHeight / 2
}

function search() {
  document.querySelector<HTMLButtonElement>('.VPNavBarSearchButton')?.click()
}

// Resolve old heading links against the newly rendered article. VitePress owns
// normal fragment navigation, including repeated clicks and history restoration.
function followMovedAnchor(hash: string) {
  if (!hash) return
  const target = document.getElementById(hash.slice(1))
  if (!(target instanceof HTMLAnchorElement) || !target.matches('.moved-anchor')) return
  const href = target.href
  requestAnimationFrame(() => {
    if (target.isConnected && route.hash === hash) router.go(href, { replace: true })
  })
}
watch(() => [route.path, route.hash], () => followMovedAnchor(route.hash), { flush: 'post' })
// Restart keyboard traversal before the skip link without disturbing history or fragments.
watch(() => route.path, () => pageStart.value?.focus({ preventScroll: true }), { flush: 'post' })
watch(page, showCurrentLink, { flush: 'post' })
onMounted(() => {
  followMovedAnchor(route.hash)
  showCurrentLink()
  try {
    if (location.pathname === '/' && !localStorage.getItem('preferred_lang') && /^zh\b/i.test(navigator.language))
      location.pathname = '/zh/'
    localStorage.setItem('preferred_lang', zh.value ? 'zh' : 'en')
  } catch {
    // Storage is optional.
  }
})
</script>

<template>
  <div class="Layout" :class="frontmatter.pageClass">
    <span ref="pageStart" tabindex="-1" />
    <a class="shell-skip" href="#VPContent">{{ zh ? '跳至正文' : 'Skip to content' }}</a>
    <VersionNoticeBar />
    <SiteHeader :zh="zh" :icons="icons" />
    <main v-if="page.isNotFound" id="VPContent" class="lost">
      <div>404</div>
      <h1>{{ zh ? '找不到这个页面' : 'Page not found' }}</h1>
      <p>{{ zh ? '请检查网址，或在文档中搜索页面标题。' : 'Check the address or search for the page title.' }}</p>
      <section>
        <a :href="currentLang.link"><ShellIcon name="back" />{{ zh ? '返回首页' : 'Home' }}</a>
        <button @click="search"><ShellIcon name="search" />{{ zh ? '搜索文档' : 'Search docs' }}</button>
      </section>
    </main>
    <main v-else-if="isHome" id="VPContent"><VPHome /></main>
    <main v-else-if="frontmatter.layout === 'page'" id="VPContent"><Content /></main>
    <div v-else class="reader VPDoc" :class="{ 'with-sidebar': hasSidebar }">
      <nav v-if="hasSidebar" ref="rail" class="rail guide-tree" :aria-label="zh ? '指南' : 'Guide'">
        <GuideTree v-for="(item, index) in sidebar" :key="item.text" :item="item" :icon="icons[index]" />
      </nav>
      <main id="VPContent" class="content-container">
        <div class="trail">
          <VPLink :href="theme.nav[0].link">{{ theme.nav[0].text }}</VPLink>
          <template v-if="group"><ShellIcon name="next" /><span>{{ group.text }}</span></template>
          <ArticleOutline mobile :zh="zh" />
        </div>
        <Content class="vp-doc" :class="{ 'external-link-icon-enabled': theme.externalLinkIcon }" />
        <VPDocFooter />
        <a class="to-start" href="#VPContent"><ShellIcon name="up" />{{ zh ? '回到顶部' : 'Back to top' }}</a>
      </main>
      <ArticleOutline :zh="zh" />
    </div>
    <SiteFooter :zh="zh" />
    <NolebaseHighlightTargetedHeading />
    <RegisterRescueWorker />
  </div>
</template>
