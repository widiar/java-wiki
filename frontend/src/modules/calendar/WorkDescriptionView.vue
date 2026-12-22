<script setup lang="ts">
import { computed } from 'vue'
import { parseDescriptionBlocks } from './workDescription'

const props = defineProps<{ text: string }>()
const blocks = computed(() => parseDescriptionBlocks(props.text))
</script>

<template>
  <div class="work-desc-view">
    <template v-for="(block, idx) in blocks" :key="idx">
      <ul v-if="block.type === 'ul'">
        <li v-for="(item, itemIdx) in block.items" :key="itemIdx">{{ item }}</li>
      </ul>
      <ol v-else-if="block.type === 'ol'" :start="block.start">
        <li v-for="(item, itemIdx) in block.items" :key="itemIdx">{{ item }}</li>
      </ol>
      <p v-else>{{ block.text }}</p>
    </template>
  </div>
</template>

<style scoped>
.work-desc-view { font-size: .88rem; line-height: 1.45; color: var(--ink); overflow-wrap: anywhere; }
.work-desc-view p { margin: 0; }
.work-desc-view p + p,
.work-desc-view ul + p,
.work-desc-view ol + p,
.work-desc-view p + ul,
.work-desc-view p + ol,
.work-desc-view ul + ol,
.work-desc-view ol + ul { margin-top: .25rem; }
.work-desc-view ul,
.work-desc-view ol { margin: 0; padding-left: 1.3rem; }
.work-desc-view ul { list-style: disc; }
.work-desc-view ol { list-style: decimal; }
</style>
