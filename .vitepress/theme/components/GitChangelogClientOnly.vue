<script setup lang="ts">
import { computed } from 'vue'
import { useData } from 'vitepress'
import history from 'virtual:nolebase-git-changelog'

const { page, lang } = useData()
const zh = computed(() => lang.value.startsWith('zh'))
// Use the plugin's page data with one native disclosure. Render subjects as
// plain text, even when a commit message contains Markdown or HTML.
const changes = computed(() => history.commits.filter(
  (commit: { paths: string[] }) => commit.paths.includes(page.value.filePath)
))
</script>

<template>
  <ClientOnly>
    <details v-if="changes.length" :key="page.filePath" class="page-history" id="changelog">
      <summary>{{ zh ? '更新历史' : 'Page history' }}</summary>
      <ul>
        <li v-for="change in changes" :key="change.hash">
          <a :href="change.repo_url + '/commit/' + change.hash">{{ change.hash.slice(0, 7) }}</a>
          {{ change.message }}
        </li>
      </ul>
      <a :href="changes[0].repo_url + '/commits/alpha/docs/' + page.filePath">
        {{ zh ? '全部记录' : 'All changes' }}
      </a>
    </details>
  </ClientOnly>
</template>
