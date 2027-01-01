<script lang="ts">
// Dismissals survive in-app navigation, independently per version state, until reload.
import { reactive } from 'vue';

const dismissed = reactive<Record<'archived' | 'alpha', boolean>>({
  archived: false,
  alpha: false,
});
</script>

<script setup lang="ts">
import ShellIcon from './ShellIcon.vue'
import { useData, useRoute } from 'vitepress';
import { computed, nextTick } from 'vue';
import { CURRENT_VERSION, KNOWN_VERSIONS, VERSION_PAGES } from '../../config/version-pages.generated.mjs';
import { activeVersion, buildPath, pageExists, versionState } from './versioning';

const { lang, frontmatter } = useData();
const route = useRoute();

const relativePath = computed(() => route.data.relativePath);
const version = computed(() => activeVersion(relativePath.value, KNOWN_VERSIONS, CURRENT_VERSION));
const state = computed(() => versionState(version.value, CURRENT_VERSION));

const isZh = computed(() => lang.value.startsWith('zh'));

const dismissLabel = computed(() => (isZh.value ? '关闭此提示' : 'Dismiss this notice'));

const visible = computed(
  () => state.value !== 'current' && !dismissed[state.value as 'archived' | 'alpha']
);

const dismiss = () => {
  const key = state.value;
  if (key === 'current') return;
  dismissed[key] = true;
  nextTick(() => {
    document.querySelector<HTMLElement>('.site-brand')?.focus();
  });
};

const stateLabel = computed(() => {
  if (state.value === 'alpha') {
    return isZh.value ? `未发布版本 ${version.value}。` : `Unreleased version ${version.value}.`;
  }
  return isZh.value ? `历史版本 ${version.value}。` : `Archived version ${version.value}.`;
});

const stateSentence = computed(() => {
  if (state.value === 'alpha') {
    return isZh.value
      ? '本页内容来自 alpha 分支，随时可能变更，不属于任何已发布版本。'
      : 'This page describes the alpha branch and may change at any time; it is not part of any released version.';
  }
  return isZh.value
    ? '本页内容为历史发布版本，不再接受更新。'
    : 'This page describes a past release and will not receive further updates.';
});

const hasSamePage = computed(() =>
  pageExists(CURRENT_VERSION, relativePath.value, KNOWN_VERSIONS, VERSION_PAGES)
);

const localeRoot = computed(() =>
  buildPath(CURRENT_VERSION, isZh.value ? 'zh/index.md' : 'index.md', KNOWN_VERSIONS, CURRENT_VERSION)
);

const noticeHref = computed(() =>
  hasSamePage.value
    ? buildPath(CURRENT_VERSION, relativePath.value, KNOWN_VERSIONS, CURRENT_VERSION)
    : localeRoot.value
);

const noticeLinkText = computed(() => {
  if (hasSamePage.value) {
    return isZh.value ? `查看本页在 ${CURRENT_VERSION} 中的版本 →` : `View this page in ${CURRENT_VERSION} →`;
  }
  return isZh.value ? '前往最新版 →' : 'Go to the latest version →';
});

const shortSha = computed(() => String(frontmatter.value.alphaCommit ?? '').slice(0, 7) || 'unknown');

const injectedAt = computed(() => {
  const iso = String(frontmatter.value.alphaInjectedAt ?? '');
  return iso.length >= 16 ? `${iso.slice(0, 10)} ${iso.slice(11, 16)}` : 'unknown';
});

const alphaMeta = computed(() =>
  isZh.value
    ? `commit ${shortSha.value} · 注入于 ${injectedAt.value} UTC`
    : `commit ${shortSha.value} · ${injectedAt.value} UTC`
);

</script>

<template>
  <div v-if="visible" class="VersionNoticeBar" :data-ut-version-state="state">
    <ShellIcon :name="state === 'alpha' ? 'branch' : 'history'" />
    <div>
      <strong>{{ stateLabel }}</strong> {{ stateSentence }}
      <small v-if="state === 'alpha'" class="notice-meta">{{ alphaMeta }}</small>
    </div>
    <a class="notice-link" :href="noticeHref" :data-ut-notice-link="noticeHref">{{ noticeLinkText }}</a>
    <button type="button" class="notice-dismiss" data-ut-notice-dismiss :aria-label="dismissLabel" @click="dismiss">
      <ShellIcon name="close" />
    </button>
  </div>
</template>
