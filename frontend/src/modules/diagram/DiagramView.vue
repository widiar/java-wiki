<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { NodeViewWrapper, nodeViewProps } from '@tiptap/vue-3'
import type { Preview } from './pages'

const props = defineProps(nodeViewProps)
const pages = computed<Preview[]>(() => props.node.attrs.pages ?? [])
const index = ref(0)
const selected = computed(() => pages.value[index.value])
watch(() => props.node.attrs.id, () => { index.value = 0 })
</script>

<template>
  <NodeViewWrapper as="figure" class="diagram" contenteditable="false">
    <img loading="lazy" :src="extension.options.previewUrl(selected?.id ?? node.attrs.id)"
      :alt="selected ? 'Draw.io diagram — ' + selected.name : 'Draw.io diagram'" />
    <div v-if="pages.length > 1" class="diagram-pages" role="group" aria-label="Diagram pages"
      @mousedown.stop @click.stop @keydown.stop>
      <button v-for="(page, i) in pages" :key="i" type="button" :aria-pressed="i === index"
        @click="index = i">{{ page.name }}</button>
    </div>
    <figcaption v-else>Draw.io diagram</figcaption>
  </NodeViewWrapper>
</template>

<style scoped>
.diagram-pages { display: flex; overflow-x: auto; border-top: 1px solid var(--line); background: var(--panel); cursor: default; }
.diagram-pages button { flex: none; white-space: nowrap; padding: .6rem 1rem; border-radius: 0; border-bottom: 3px solid transparent; }
.diagram-pages button[aria-pressed=true] { background: var(--tint); border-bottom-color: var(--accent); color: var(--accent); font-weight: 600; }
</style>
