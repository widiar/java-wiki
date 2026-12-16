<script setup lang="ts">
import { ref } from 'vue'
import Modal from '../../shared/Modal.vue'
import { api, message } from '../wiki/api'
import GraphCanvas from './GraphCanvas.vue'
import { newGraph, type SavedGraph } from './graphModel'

const emit = defineEmits<{ close: []; saved: [graph: SavedGraph] }>()
const name = ref('')
const graph = ref(newGraph())
const busy = ref(false)
const error = ref('')

async function save() {
  if (busy.value || !name.value.trim()) return
  busy.value = true
  error.value = ''
  try {
    const saved = await api<SavedGraph>('graphs', 'POST', { name: name.value.trim(), definition: graph.value })
    emit('saved', saved)
  } catch (e) { error.value = message(e) }
  finally { busy.value = false }
}
</script>
<template>
  <Modal title="Cinematic Flow" class="graph-editor" :busy="busy" @cancel="emit('close')">
    <div class="flow-bar">
      <input v-model="name" aria-label="Graph name" placeholder="Graph name" maxlength="240" autofocus />
      <button @click="emit('close')" :disabled="busy">Cancel</button>
      <button class="primary" @click="save()" :disabled="busy || !name.trim()">Save graph</button>
    </div>
    <p v-if="error" role="alert">{{ error }}</p>
    <div class="flow-layout">
      <GraphCanvas :graph="graph" editable />
      <label>Label<input v-model="graph.nodes[0].label" /></label>
    </div>
  </Modal>
</template>
<style>
.workspace dialog.graph-editor { width: 100vw; height: 100dvh; max-width: none; max-height: none; border: 0; border-radius: 0; }
.graph-editor[open] { display: flex; flex-direction: column; }
.graph-editor h2 { font-size: 1rem; color: var(--accent); margin-bottom: .5rem; }
.flow-bar { display: flex; gap: .5rem; align-items: center; flex-wrap: wrap; }
.workspace .flow-bar input { flex: 1; min-width: 9rem; }
.flow-layout { flex: 1; display: grid; grid-template-columns: minmax(0,1fr) 15rem; gap: 1rem; min-height: 0; }
</style>
