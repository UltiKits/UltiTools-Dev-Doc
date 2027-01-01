<script setup lang="ts">
import { useData } from 'vitepress'
import { VPLink } from 'vitepress/theme'
import { useLangs } from '../composables/versioned-langs'
import ShellIcon from './ShellIcon.vue'
import UtVersionSwitcher from './UtVersionSwitcher.vue'

defineProps<{ mobile?: boolean, zh: boolean }>()
const portal = 'https://panel.ultikits.com/developer'
const { theme, page, isDark } = useData()
const { localeLinks } = useLangs({ linkToCorrespondingPage: true })
</script>

<template>
  <div class="shell-settings">
    <UtVersionSwitcher v-if="mobile" />
    <a v-for="locale in localeLinks" :key="locale.link" class="site-locale" :href="locale.link" :aria-label="locale.text">
      <ShellIcon name="lang" /><span>{{ locale.text }}</span>
    </a>
    <button class="shell-theme" :aria-label="zh ? '深色模式' : 'Dark mode'" role="switch"
      :aria-checked="isDark" @click="isDark = !isDark">
      <ShellIcon name="sun" /><ShellIcon name="moon" />
    </button>
    <a v-if="!mobile" class="site-portal" :href="portal" target="_blank" rel="noopener">
      {{ zh ? '开发者平台' : 'Developer portal' }}<ShellIcon name="out" />
    </a>
  </div>
  <nav class="shell-links" :aria-label="zh ? '主导航' : 'Main navigation'">
    <VPLink v-for="item in theme.nav" :key="item.link" :href="item.link" :target="item.target" no-icon
      :class="{ 'user-docs': !item.activeMatch }"
      :aria-current="item.activeMatch && new RegExp(item.activeMatch).test('/' + page.relativePath) ? 'location' : undefined">
      {{ item.text }}
    </VPLink>
    <a v-if="mobile" class="site-portal" :href="portal" target="_blank" rel="noopener">
      {{ zh ? '开发者平台' : 'Developer portal' }}<ShellIcon name="out" />
    </a>
    <details class="shell-fly">
      <summary>{{ zh ? '社区' : 'Community' }} <ShellIcon name="down" /></summary>
      <div class="community-links">
        <a v-for="social in theme.socialLinks" :key="social.link" :href="social.link">
          {{ social.ariaLabel }}
          <ShellIcon name="out" />
        </a>
        <a class="user-docs" :href="theme.nav.find(item => !item.activeMatch).link">{{ zh ? '用户文档' : 'User docs' }}</a>
      </div>
    </details>
  </nav>
</template>
