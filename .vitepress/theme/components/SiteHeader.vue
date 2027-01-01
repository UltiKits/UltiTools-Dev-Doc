<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useData } from 'vitepress'
import { VPNavBarSearch, useLayout } from 'vitepress/theme'
import { useMediaQuery } from '@vueuse/core'
import { getSidebar } from 'vitepress/dist/client/theme-default/support/sidebar.js'
import { useLangs } from '../composables/versioned-langs'
import ShellIcon from './ShellIcon.vue'
import UtVersionSwitcher from './UtVersionSwitcher.vue'
import SiteMenu from './SiteMenu.vue'
import GuideTree from './GuideTree.vue'

defineProps<{ zh: boolean, icons: string[] }>()
const { page, theme } = useData()
const { sidebar } = useLayout()
const { currentLang } = useLangs()
const menu = ref<HTMLDialogElement>()
const trigger = ref<HTMLButtonElement>()
const open = ref(false)
const guides = computed(() => sidebar.value.length ? sidebar.value :
  getSidebar(theme.value.sidebar, theme.value.nav[0].link))
function close() {
  if (!menu.value?.open) return
  menu.value.close()
  open.value = false
  trigger.value?.focus({ preventScroll: true })
}
watch([useMediaQuery('(min-width: 960px)'), page], close)
</script>

<template>
  <header class="site-header">
    <div class="mast">
      <a class="site-brand" :href="currentLang.link"><ShellIcon name="mark" />UltiTools<span>Docs</span></a>
      <UtVersionSwitcher />
      <SiteMenu :zh="zh" />
      <VPNavBarSearch />
      <button ref="trigger" class="site-menu" :aria-label="zh ? '菜单' : 'Navigation'" aria-haspopup="dialog"
        :aria-expanded="open" @click="open = true; menu?.showModal()"><ShellIcon name="menu" /></button>
    </div>
  </header>
  <dialog ref="menu" class="site-drawer" :aria-label="zh ? '菜单' : 'Navigation'" @cancel.prevent="close"
    @click="($event.target.closest('a') || ($event.target === menu && $event.clientX < menu.getBoundingClientRect().left)) && close()"
    @keydown="($event.key === '/' || ($event.key === 'k' && ($event.ctrlKey || $event.metaKey))) && close()">
    <div class="drawer-head">
      <strong>{{ zh ? '菜单' : 'Navigation' }}</strong>
      <button autofocus :aria-label="zh ? '关闭菜单' : 'Close menu'" @click="close"><ShellIcon name="close" /></button>
    </div>
    <template v-if="open">
      <SiteMenu :zh="zh" mobile />
      <nav class="guide-tree" :aria-label="zh ? '指南' : 'Guide'">
        <GuideTree v-for="(item, index) in guides" :key="item.text" :item="item" :icon="icons[index]" />
      </nav>
    </template>
  </dialog>
</template>
