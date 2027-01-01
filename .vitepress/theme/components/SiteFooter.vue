<script setup lang="ts">
import { useData } from 'vitepress'
import { computed } from 'vue'
import { CURRENT_VERSION, KNOWN_VERSIONS, VERSION_PAGES } from '../../config/version-pages.generated.mjs'
import { activeVersion, buildPath } from './versioning'
import ShellIcon from './ShellIcon.vue'

const props = defineProps<{ zh: boolean }>()
const { theme, frontmatter, page } = useData()
const releaseNotes = computed(() => {
  const version = activeVersion(page.value.relativePath, KNOWN_VERSIONS, CURRENT_VERSION)
  const release = version.slice(1).replace(/-SNAPSHOT$/, '')
  const path = 'guide/release-notes/' + release
  // Early snapshots may only carry notes for the latest stable release.
  const target = VERSION_PAGES[version].includes(path) ? path : 'guide/release-notes/' + CURRENT_VERSION.slice(1)
  if (frontmatter.value.home?.footer) return './' + target + '.html'
  return buildPath(version, (props.zh ? 'zh/' : '') + target, KNOWN_VERSIONS, CURRENT_VERSION)
})
</script>

<template>
  <footer class="site-footer">
    <div class="footer-links">
      <div>
        <strong><ShellIcon name="mark" />UltiTools</strong>
        {{ frontmatter.home?.platform ?? (zh ? '开发文档' : 'Developer documentation') }}
        <!-- Preserve bookmarks to the former generated home contributor section. -->
        <template v-if="frontmatter.layout === 'home' && frontmatter.gitChangelog === false">
          <h2 :id="zh ? '贡献者' : 'contributors'">{{ zh ? '贡献者' : 'Contributors' }}</h2>
          <a href="https://github.com/UltiKits/UltiTools-Dev-Doc/graphs/contributors">
            {{ frontmatter.authors?.join(', ') || 'GitHub' }}
          </a>
        </template>
      </div>
      <template v-if="frontmatter.home?.footer">
        <div v-for="[title, links] in frontmatter.home.footer" :key="title">
          <h2>{{ title }}</h2>
          <a v-for="[label, href] in links" :key="href"
            :href="href === './guide/release-notes/' ? releaseNotes : href" :target="href === '/api/' ? '_self' : undefined">
            {{ label }}<ShellIcon v-if="href.startsWith('https:')" name="out" />
          </a>
        </div>
      </template>
      <template v-else>
        <div>
          <h2>{{ zh ? '参考' : 'Reference' }}</h2>
          <a :href="releaseNotes">{{ zh ? '发布说明' : 'Release notes' }}</a>
          <a :href="(zh ? '/zh' : '') + '/guide/reference/errors.html'">{{ zh ? '错误码' : 'Error codes' }}</a>
          <a :href="(zh ? '/zh' : '') + '/guide/advanced/upgrading-to-7.html'">{{ zh ? '从 6.x 升级' : 'Upgrade from 6.x' }}</a>
          <a :href="(zh ? '/zh' : '') + '/guide/advanced/upgrading-within-7.html'">{{ zh ? '7.x 版本升级' : 'Upgrade within 7.x' }}</a>
        </div>
        <div>
          <h2>{{ zh ? '社区' : 'Community' }}</h2>
          <a v-for="social in theme.socialLinks" :key="social.link" :href="social.link">
            {{ social.ariaLabel }}
          </a>
        </div>
        <div>
          <h2>{{ zh ? '服主' : 'Server owners' }}</h2>
          <a :href="theme.nav.find(item => !item.activeMatch).link">{{ zh ? '用户文档' : 'User documentation' }}</a>
        </div>
      </template>
    </div>
    <div class="site-legal">{{ theme.footer.message }}　{{ theme.footer.copyright }}</div>
  </footer>
</template>
