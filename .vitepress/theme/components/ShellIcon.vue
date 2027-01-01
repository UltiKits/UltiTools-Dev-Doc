<script lang="ts">
const paths: Record<string, string> = {
  book: 'M12 6C8 4 5 4 2 5v14q5-1 10 1 5-2 10-1V5q-5-1-10 1Zm0 0v14',
  box: 'm12 2 10 5.4v9.2L12 22 2 16.6V7.4L12 2Zm0 20v-9L2 7.4m10 5.6 10-5.6M7 4.7l10 5.6',
  layers: 'm2 7 10-5 10 5-10 5L2 7Zm0 5 10 5 10-5M2 17l10 5 10-5',
  user: 'M16 8a4 4 0 1 1-8 0 4 4 0 0 1 8 0ZM4 21v-2q0-4 8-4t8 4v2',
  pulse: 'M2 12h5l3-8 4 16 3-8h5',
  ui: 'M3 4h18v16H3zm0 5h18M9 9v11',
  tool: 'M14 3a6 6 0 0 0-5 8L3 17q-2 4 3 4l7-7a6 6 0 0 0 8-6l-4 3-4-4 3-4Z',
  send: 'M3 10 21 3l-7 18-3-8-8-3Zm8 3 10-10',
  server: 'M3 4h18v6H3zm0 10h18v6H3zM6 7h1m-1 10h1',
  file: 'M5 2h9l5 5v15H5V2Zm9 0v6h5M8 12h8m-8 4h5',
  code: 'm7 7-5 5 5 5m10-10 5 5-5 5M14 3l-4 18',
  history: 'M4 5v6h6M4 11a8.5 8.5 0 1 1 2 7M12 7v6l3 2',
  lang: 'M2 5h12m-6-3v3m3 0C10 11 6 15 2 17m3-9c1 3 4 6 7 7m0 6 5-13 5 13m-8-4h6',
  moon: 'M20.5 14A9 9 0 0 1 10 3a9 9 0 1 0 10.5 11Z',
  sun: 'M17 12a5 5 0 1 1-10 0 5 5 0 0 1 10 0ZM12 2v2m0 16v2M2 12h2m16 0h2M5 5l1 1m12 12 1 1M5 19l1-1M18 6l1-1',
  next: 'm9 6 6 6-6 6',
  down: 'm6 9 6 6 6-6',
  menu: 'M3 5h18M3 12h18M3 19h18',
  close: 'm6 6 12 12M6 18 18 6',
  out: 'M7 17 18 6M7 6h11v11',
  toc: 'M8 6h13M8 12h13M8 18h13M3 6h.5M3 12h.5M3 18h.5',
  up: 'm6 14 6-6 6 6',
  back: 'M20 12H4m6-6-6 6 6 6',
  search: 'M17 10a7 7 0 1 1-14 0 7 7 0 0 1 14 0Zm-2 5 6 6',
  branch: 'M6 3v12m0 0a3 3 0 1 0 0 6 3 3 0 1 0 0-6m0 0c8 0 12-2 12-6m0 0a3 3 0 1 0 0-6 3 3 0 1 0 0 6',
}
</script>

<script setup lang="ts">
defineProps<{ name: string }>()
</script>

<template>
  <svg v-if="name === 'mark'" class="shell-mark" aria-hidden="true" viewBox="18 31.85 223 153.65"><path d="M18 185.5V183.63L82.73 31.85L125.84 132.89L127.23 133.52L126.1 134.33L104.23 185.5Z" fill="#617ce6"></path><path d="M126.84 133.52L127.88 132.78L172.75 31.85L241 185.5H150.38L127.58 134.31Z" fill="#5f7ce8"></path></svg>
  <svg v-else class="shell-icon" :class="'i-' + name" aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round">
    <path :d="paths[name]" />
  </svg>
</template>
