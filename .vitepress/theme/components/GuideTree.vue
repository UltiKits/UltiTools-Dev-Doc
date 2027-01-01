<script setup lang="ts">
import { useData } from 'vitepress'
import { VPLink } from 'vitepress/theme'
import type { DefaultTheme } from 'vitepress/theme'
import { computed, ref, watch } from 'vue'
import { hasActiveLink } from 'vitepress/dist/client/theme-default/support/sidebar.js'
import ShellIcon from './ShellIcon.vue'

const { page, lang } = useData()
const props = defineProps<{ item: DefaultTheme.SidebarItem, icon?: string }>()
const current = computed(() => props.item.link && hasActiveLink(page.value.relativePath, '', { link: props.item.link }, true))
const expanded = ref(false)
watch(() => page.value.relativePath, path => {
  if (hasActiveLink(path, '', props.item, true) || (props.icon === 'box' && path.endsWith('/quick-start.md')))
    expanded.value = true
}, { immediate: true })
</script>

<template>
  <div class="guide-node">
    <div class="guide-row">
      <VPLink v-if="item.link" class="guide-link" :href="item.link" :target="item.target"
        :aria-current="current ? 'page' : undefined">{{ item.text }}</VPLink>
      <button v-if="item.items?.length" :aria-expanded="expanded" @click="expanded = !expanded"
        :aria-label="item.link ? (lang.startsWith('zh') ? '展开或收起' : 'Toggle ') + item.text : undefined">
        <ShellIcon v-if="icon" :name="icon" />
        <span v-if="!item.link">{{ item.text }}</span>
        <ShellIcon name="next" />
      </button>
    </div>
    <div v-if="item.items?.length" class="guide-children" :class="{ collapsed: !expanded }">
      <GuideTree v-for="child in item.items" :key="child.link || child.text" :item="child" />
    </div>
  </div>
</template>
