<script setup lang="ts">
import { computed } from 'vue'
import { useData, useRoute } from 'vitepress'
import { CURRENT_VERSION, KNOWN_VERSIONS, VERSION_PAGES } from '../../config/version-pages.generated.mjs'
import { activeVersion, buildPath, compareVersions, pageExists, versionState } from './versioning'
import ShellIcon from './ShellIcon.vue'

const route = useRoute()
const { lang } = useData()
const isZh = computed(() => lang.value.startsWith('zh'))
const relativePath = computed(() => route.data.relativePath)
const active = computed(() => activeVersion(relativePath.value, KNOWN_VERSIONS, CURRENT_VERSION))
const rowVersions = computed(() =>
  [CURRENT_VERSION, ...[...KNOWN_VERSIONS].sort(compareVersions)].filter(v => v !== active.value)
)

interface VersionRow {
  version: string;
  href: string;
  unreleased: boolean;
}

const rows = computed<VersionRow[]>(() =>
  rowVersions.value.map((target) => {
    const samePage = pageExists(target, relativePath.value, KNOWN_VERSIONS, VERSION_PAGES);
    const fallbackRelativePath = isZh.value ? 'zh/index.md' : 'index.md';
    const href = buildPath(
      target,
      samePage ? relativePath.value : fallbackRelativePath,
      KNOWN_VERSIONS,
      CURRENT_VERSION
    );
    return {
      version: target,
      href,
      unreleased: versionState(target, CURRENT_VERSION) === 'alpha'
    };
  })
);

const switchLabel = computed(() => (isZh.value ? '切换版本' : 'Switch version'));
const badgeText = computed(() => (isZh.value ? '未发布' : 'Unreleased'));
const olderVersionsLink = computed(() => ({
  text: isZh.value ? '更早版本（下载）' : 'Older versions (download)',
  link: 'https://github.com/UltiKits/UltiTools-Dev-Doc/releases'
}));

</script>

<template>
  <div class="UtVersionSwitcher" :data-ut-active-version="active">
    <details class="shell-fly">
      <summary :aria-label="switchLabel + ' ' + active">{{ active }} <ShellIcon name="down" /></summary>
      <div>
        <a v-for="row in rows" :key="row.version" :href="row.href" :data-ut-version-link="row.href">
          {{ row.version }}
          <span v-if="row.unreleased" data-ut-unreleased-badge>{{ badgeText }}</span>
        </a>
        <a :href="olderVersionsLink.link">{{ olderVersionsLink.text }}</a>
      </div>
    </details>
  </div>
</template>
