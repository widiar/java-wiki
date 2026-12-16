<script setup lang="ts">
import type { Component } from 'vue'
defineProps<{ label: string; icon: Component; active?: boolean }>()
</script>
<template>
  <button type="button" class="tool-button" :aria-label="label" :title="label"
    :aria-pressed="active" @mousedown.prevent>
    <component :is="icon" :size="17" aria-hidden="true" />
  </button>
</template>
