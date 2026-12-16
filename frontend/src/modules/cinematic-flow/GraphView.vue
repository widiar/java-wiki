<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { NodeViewWrapper, nodeViewProps } from '@tiptap/vue-3'
import { api, message } from '../wiki/api'
import GraphPlayer from './GraphPlayer.vue'
import type { SavedGraph } from './graphModel'

const props = defineProps(nodeViewProps)
import type { GraphActions } from './GraphBlock'
const actions: GraphActions | undefined = props.extension.options.actions
const loaded = ref<SavedGraph>()
const graph = computed(() => actions?.updated(props.node.attrs.id) ?? loaded.value)
const error = ref('')
watch(() => props.node.attrs.id, async (id, _, cleanup) => {
  let current = true
  cleanup(() => { current = false })
  error.value = ''
  loaded.value = undefined
  try {
    const data = await api<SavedGraph>((props.extension.options.publicOnly ? 'public/' : '') + 'graphs/' + id)
    if (current) loaded.value = data
  } catch (e) { if (current) error.value = message(e) }
}, { immediate: true })
</script>
<template>
  <NodeViewWrapper class="graph-block" contenteditable="false">
    <p v-if="error" role="alert">{{ error }}</p>
    <template v-else-if="graph">
      <div class="graph-title">
        <h3>{{ graph.name }}</h3>
        <button v-if="actions?.enabled()" type="button" @click.stop="actions.edit(graph)">Edit graph</button>
      </div>
      <GraphPlayer :graph="graph.definition" />
    </template>
    <p v-else>Loading graph…</p>
  </NodeViewWrapper>
</template>
<style>
.graph-block { margin: 1rem 0; border: 1px solid var(--line); border-radius: .7rem; overflow: hidden; }
.graph-title { display: flex; align-items: center; justify-content: space-between; padding-right: .6rem; }
.graph-block h3 { font-size: 1rem; margin: .8rem; }
.graph-block .flow-player { height: clamp(20rem, 50vh, 35rem); }
</style>
