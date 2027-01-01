<script setup>
defineProps({ name: String })
</script>
<template>
  <svg
    aria-hidden="true"
    :class="['ic', name]"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    stroke-width="1.8"
    stroke-linejoin="round"
    stroke-linecap="round"
  >
    <use :href="'#home-' + name" />
  </svg>
</template>
