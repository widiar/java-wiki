<script setup lang="ts">
import Select from '../../shared/Select.vue'
import { ref, computed, onMounted, onUnmounted } from 'vue'
import UnsavedChangesModal from '../../shared/UnsavedChangesModal.vue'
import Modal from '../../shared/Modal.vue'
import { api, message, RequestError } from '../wiki/api'
import GraphPlayer from './GraphPlayer.vue'
import { graphHistory } from './graphHistory'
import { schedule, type Branch } from './simulation'
import ImportReport from './converter/ImportReport.vue'
import type { Conversion } from './converter/mapCells'
import Properties from './Properties.vue'
import { connect, addNode, nodeTypes, type NodeType, type GraphNode, newGraph, type SavedGraph } from './graphModel'

const emit = defineEmits<{ close: []; saved: [graph: SavedGraph] }>()
const props = defineProps<{ initial?: SavedGraph; conversion?: Conversion }>()
const name = ref(props.initial?.name ?? '')
const graph = ref(props.initial ? JSON.parse(JSON.stringify(props.initial.definition)) as ReturnType<typeof newGraph> : props.conversion?.graph ?? newGraph())
const { undo, redo, previous: undoStack, next: redoStack } = graphHistory(graph)
const selected = ref<string | undefined>(graph.value.nodes[0]?.id)
const canvas = ref<InstanceType<typeof GraphPlayer>>()
function insert(type: NodeType, point?: { x: number; y: number }) {
  selected.value = addNode(graph.value, type, point)
}
function drop(event: DragEvent) {
  const type = event.dataTransfer?.getData('application/x-flow-node') as NodeType
  if (!nodeTypes.includes(type)) return
  const rect = (event.currentTarget as HTMLElement).getBoundingClientRect()
  insert(type, canvas.value?.flow()?._screenToWorld(event.clientX - rect.left, event.clientY - rect.top))
}
function move(node: GraphNode) {
  const target = graph.value.nodes.find(n => n.id === node.id)
  if (target) Object.assign(target, { x: node.x, y: node.y })
  selected.value = node.id
}
const branch = ref<Branch>('success')
const steps = computed(() => schedule(graph.value, branch.value))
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

const confirming = ref(false)
async function save(confirmPublic = false) {
  confirming.value = false
  if (busy.value || !name.value.trim()) return
  busy.value = true
  error.value = ''
  try {
    const previous = props.initial
    const saved = await api<SavedGraph>(previous ? 'graphs/' + previous.id : 'graphs', previous ? 'PUT' : 'POST',
      { name: name.value.trim(), definition: graph.value, modified: previous?.modified, confirmPublic })
    emit('saved', saved)
  } catch (e) {
    if (e instanceof RequestError && e.status === 412) confirming.value = true
    else if (e instanceof RequestError && e.status === 409) error.value = 'Graph changed in another session. Copy your graph changes before reopening it.'
    else error.value = message(e)
  }
  finally { busy.value = false }
}
</script>
<template>
  <Modal title="Cinematic Flow" class="graph-editor" :busy="busy" @cancel="close">
    <Modal v-if="confirming" title="Update public graph?" @cancel="confirming = false">
      <p>This graph appears on public pages. Guests will see your changes.</p>
      <div class="dms-actions">
        <button autofocus @click="confirming = false">Cancel</button>
        <button class="primary" @click="save(true)">Update public graph</button>
      </div>
    </Modal>
    <UnsavedChangesModal v-if="leaving" @stay="leaving = false" @discard="emit('close')" />
    <div class="flow-bar">
      <input v-model="name" aria-label="Graph name" placeholder="Graph name" maxlength="240" autofocus />
      <button :disabled="!undoStack.length" @click="undo">Undo</button>
      <button :disabled="!redoStack.length" @click="redo">Redo</button>
      <button @click="canvas?.flow()?.zoomOut()" aria-label="Zoom out">−</button>
      <button @click="canvas?.flow()?.zoomIn()" aria-label="Zoom in">+</button>
      <button @click="canvas?.flow()?.fitView()">Fit to screen</button>
      <button @click="close" :disabled="busy">Cancel</button>
      <button class="primary" @click="save()" :disabled="busy || !name.trim()">Save graph</button>
    </div>
    <p v-if="error" role="alert">{{ error }}</p>
    <ImportReport v-if="conversion" :conversion="conversion" />
    <div class="flow-layout">
      <section class="palette">
        <label>Preview path<Select v-model="branch" :options="[{ value: 'success', label: 'Success' }, { value: 'failure', label: 'Failure' }]" /></label>
        <ol><li v-for="step in steps" :key="step.edge.id">{{ step.start }} ms · {{ step.edge.label || graph.nodes.find(n => n.id === step.edge.to)?.label }}</li></ol>
        <h3>Components</h3>
        <p>Hover a node and drag one of its blue handles onto another node to connect.</p>
        <button v-for="type in nodeTypes" :key="type" draggable="true" @click="insert(type)"
          @dragstart="$event.dataTransfer?.setData('application/x-flow-node', type)">{{ type }}</button>
      </section>
      <GraphPlayer ref="canvas" :graph="graph" v-model:branch="branch" editable @dragover.prevent @drop.prevent="drop" @connect="connect(graph, $event.from, $event.to, $event.fromPort, $event.toPort)" @select="selected = $event" @move="move" />
      <Properties v-model="graph" v-model:selected="selected" />
    </div>
  </Modal>
</template>
<style>
.workspace dialog.graph-editor { width: 100vw; height: 100dvh; max-width: none; max-height: none; border: 0; border-radius: 0; }
.graph-editor[open] { display: flex; flex-direction: column; }
.graph-editor h2 { font-size: 1rem; color: var(--accent); margin-bottom: .5rem; }
.flow-bar { display: flex; gap: .5rem; align-items: center; flex-wrap: wrap; }
.workspace .flow-bar input { flex: 1; min-width: 9rem; }
.flow-layout { flex: 1; display: grid; grid-template-columns: 10rem minmax(0,1fr) 15rem; gap: 1rem; min-height: 0; }
@media (max-width: 48rem) {
  .flow-layout { display: flex; flex-direction: column; overflow: auto; }
  .flow-layout .palette, .flow-layout .properties { overflow: visible; min-height: auto; }
  .graph-editor .palette button { width: auto; display: inline-flex; }
}
</style>
