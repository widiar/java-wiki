<script setup lang="ts">
import type { Conversion } from './mapCells'
defineProps<{ conversion: Conversion }>()
</script>
<template>
  <section class="import-report">
    <strong>Imported preview</strong> · {{ conversion.graph.nodes.length }} nodes · {{ conversion.graph.edges.length }} connections
    <details v-if="conversion.warnings.length" open>
      <summary>Review {{ conversion.warnings.length }} conversion notes</summary>
      <ul><li v-for="(warning, index) in conversion.warnings" :key="index">{{ warning }}</li></ul>
    </details>
  </section>
</template>
<style scoped>
.import-report { background: var(--tint); padding: .75rem; margin: .5rem 0; max-height: 22vh; overflow: auto; border-radius: .5rem; }
summary { cursor: pointer; color: var(--accent); }
</style>
