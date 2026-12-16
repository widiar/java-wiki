<script setup lang="ts">
import { ref, watch } from 'vue'
import { NodeViewWrapper, nodeViewProps } from '@tiptap/vue-3'
import { api, message } from '../wiki/api'
import GraphPlayer from './GraphPlayer.vue'
import type { SavedGraph } from './graphModel'

const props = defineProps(nodeViewProps)
const graph = ref<SavedGraph>()
const error = ref('')
watch(() => props.node.attrs.id, async (id, _, cleanup) => {
  let current = true
  cleanup(() => { current = false })
  error.value = ''
  graph.value = undefined
  try {
    const data = await api<SavedGraph>((props.extension.options.publicOnly ? 'public/' : '') + 'graphs/' + id)
    if (current) graph.value = data
  } catch (e) { if (current) error.value = message(e) }
}, { immediate: true })
</script>
<template>
  <NodeViewWrapper class="graph-block" contenteditable="false">
    <p v-if="error" role="alert">{{ error }}</p>
    <template v-else-if="graph">
      <h3>{{ graph.name }}</h3>
      <GraphPlayer :graph="graph.definition" />
    </template>
    <p v-else>Loading graph…</p>
  </NodeViewWrapper>
</template>
<style>
.graph-block { margin: 1rem 0; border: 1px solid var(--line); border-radius: .7rem; overflow: hidden; }
.graph-block h3 { font-size: 1rem; margin: .8rem; }
.graph-block .flow-player { height: clamp(20rem, 50vh, 35rem); }
</style>
