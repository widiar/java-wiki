<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue'
import UnsavedChangesModal from '../../shared/UnsavedChangesModal.vue'
import Modal from '../../shared/Modal.vue'
import { api, message } from '../wiki/api'
import GraphCanvas from './GraphCanvas.vue'
import { newGraph, type SavedGraph } from './graphModel'

const emit = defineEmits<{ close: []; saved: [graph: SavedGraph] }>()
const props = defineProps<{ initial?: SavedGraph }>()
const name = ref(props.initial?.name ?? '')
const graph = ref(props.initial ? JSON.parse(JSON.stringify(props.initial.definition)) as ReturnType<typeof newGraph> : newGraph())
const snapshot = JSON.stringify([name.value, graph.value])
const dirty = computed(() => JSON.stringify([name.value, graph.value]) !== snapshot)
const leaving = ref(false)
function close() {
  if (dirty.value) leaving.value = true
  else emit('close')
}
function warn(event: BeforeUnloadEvent) {
  if (dirty.value) { event.preventDefault(); event.returnValue = true }
}
onMounted(() => window.addEventListener('beforeunload', warn))
onUnmounted(() => window.removeEventListener('beforeunload', warn))
const busy = ref(false)
const error = ref('')

async function save() {
  if (busy.value || !name.value.trim()) return
  busy.value = true
  error.value = ''
  try {
    const previous = props.initial
    const saved = await api<SavedGraph>(previous ? 'graphs/' + previous.id : 'graphs', previous ? 'PUT' : 'POST',
      { name: name.value.trim(), definition: graph.value, modified: previous?.modified })
    emit('saved', saved)
  } catch (e) { error.value = message(e) }
  finally { busy.value = false }
}
</script>
<template>
  <Modal title="Cinematic Flow" class="graph-editor" :busy="busy" @cancel="close">
    <UnsavedChangesModal v-if="leaving" @stay="leaving = false" @discard="emit('close')" />
    <div class="flow-bar">
      <input v-model="name" aria-label="Graph name" placeholder="Graph name" maxlength="240" autofocus />
      <button @click="close" :disabled="busy">Cancel</button>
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
