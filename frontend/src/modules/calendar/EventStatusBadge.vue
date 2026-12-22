<script setup lang="ts">
import { statusLabels, type Entry } from './calendar'

defineProps<{ entry: Entry }>()
</script>

<template>
  <div v-if="entry.status" class="event-status">
    <span class="status-badge" :data-status="entry.status">{{ statusLabels[entry.status] }}</span>
    <span v-if="entry.rescheduledFrom">dari {{ entry.rescheduledFrom }}</span>
    <p v-if="entry.statusNote">{{ entry.statusNote }}</p>
  </div>
</template>

<style scoped>
.event-status { display:flex; flex-wrap:wrap; align-items:center; gap:.4rem; margin-block:.35rem; font-size:.82rem; color:var(--muted); }
.event-status p { flex-basis:100%; margin:0; white-space:pre-wrap; overflow-wrap:anywhere; }
.status-badge { padding:.1rem .5rem; border-radius:1rem; font-weight:700; color:white; background:#a34d0c; }
.status-badge[data-status=done] { background:#06755e; }
.status-badge[data-status=canceled] { background:#b22c4e; }
</style>
