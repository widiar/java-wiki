<script setup lang="ts">
import { PanelRight } from '@lucide/vue'
import type { Reconnect } from './engine'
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
import { copySelection, pasteSelection, removeNode, connect, addNode, nodeTypes, type NodeType, type GraphNode, newGraph, type SavedGraph } from './graphModel'

const emit = defineEmits<{ close: []; saved: [graph: SavedGraph] }>()
const props = defineProps<{ initial?: SavedGraph; conversion?: Conversion }>()
const name = ref(props.initial?.name ?? '')
const graph = ref(props.initial ? JSON.parse(JSON.stringify(props.initial.definition)) as ReturnType<typeof newGraph> : props.conversion?.graph ?? newGraph())
const { undo, redo, previous: undoStack, next: redoStack } = graphHistory(graph)
const selection = ref(graph.value.nodes.slice(0, 1).map(node => node.id))
const selectedIds = computed(() => {
  const existing = new Set(graph.value.nodes.map(node => node.id))
  return selection.value.filter(id => existing.has(id))
})
const selected = computed(() => selectedIds.value.at(-1))
const labels = ref<{ id: string; node: boolean; label: string; sublabel: string }>()
function editLabel(id: string) {
  const node = graph.value.nodes.find(n => n.id === id)
  const item = node ?? graph.value.edges.find(e => e.id === id)
  if (!item || busy.value) return
  if (node) selectNode(id)
  else selectEdge(id)
  labels.value = { id, node: !!node, label: item.label, sublabel: item.sublabel ?? '' }
}
function applyLabel() {
  const draft = labels.value
  if (!draft || (draft.node && !draft.label.trim())) return
  const items = draft.node ? graph.value.nodes : graph.value.edges
  const item = items.find(entry => entry.id === draft.id)
  if (item) {
    item.label = draft.label.trim()
    if (draft.sublabel.trim()) item.sublabel = draft.sublabel.trim()
    else delete item.sublabel
  }
  labels.value = undefined
}
function resize(node: GraphNode) {
  const target = graph.value.nodes.find(n => n.id === node.id)
  if (target) Object.assign(target, { x: node.x, y: node.y, width: node.width, height: node.height })
}
const edgeId = ref<string>()
const properties = ref(true)
const menu = ref<{ id: string; left: number; top: number }>()
function selectNodes(ids: string[]) {
  edgeId.value = undefined
  selection.value = ids
}
function selectNode(id?: string, toggle = false) {
  if (!id || !toggle) return selectNodes(id ? [id] : [])
  const ids = selectedIds.value
  selectNodes(ids.includes(id) ? ids.filter(value => value !== id) : [...ids, id])
}
function selectEdge(id?: string) {
  selection.value = []
  edgeId.value = id
}
function reconnect(change: Reconnect) {
  const edge = graph.value.edges.find(e => e.id === change.id)
  if (!edge) return
  edge[change.end] = change.node
  edge[change.end === 'from' ? 'fromPort' : 'toPort'] = change.port
}
function openCondition(id: string, event: MouseEvent) {
  selectNode(id)
  menu.value = { id, left: Math.max(0, Math.min(event.clientX, window.innerWidth - 185)),
    top: Math.max(0, Math.min(event.clientY, window.innerHeight - 155)) }
}
function setCondition(value?: boolean) {
  const node = graph.value.nodes.find(n => n.id === menu.value?.id)
  if (node?.type === 'conditional') node.condition = value
  menu.value = undefined
}
// Keep graph data local to this editor, independent of the system text clipboard.
const clipboard = ref<ReturnType<typeof copySelection>>()
let offset = 0
function copyNodes() {
  if (!selectedIds.value.length) return
  clipboard.value = copySelection(graph.value, selectedIds.value)
  offset = 0
}
function pasteNodes() {
  if (!clipboard.value) return
  offset += 32
  selectNodes(pasteSelection(graph.value, clipboard.value, offset))
}
function shortcut(event: KeyboardEvent) {
  if (event.repeat || event.defaultPrevented || busy.value || labels.value || confirming.value || leaving.value ||
    !(event.target instanceof HTMLElement) || event.target.isContentEditable ||
    event.target.closest('input,textarea,select,[role=combobox],[role=listbox]')) return
  if ((event.ctrlKey || event.metaKey) && !event.altKey && !event.shiftKey) {
    const key = event.key.toLowerCase()
    if (key === 'c' && selectedIds.value.length) copyNodes()
    else if (key === 'v' && clipboard.value) pasteNodes()
    else return
    event.preventDefault()
    event.stopPropagation()
    return
  }
  if (event.key !== 'Delete') return
  if (edgeId.value) graph.value.edges = graph.value.edges.filter(e => e.id !== edgeId.value)
  else if (selected.value) {
    for (const id of selectedIds.value) removeNode(graph.value, id)
  } else return
  event.preventDefault()
  selectNode()
  menu.value = undefined
}
const canvas = ref<InstanceType<typeof GraphPlayer>>()
function insert(type: NodeType, point?: { x: number; y: number }) {
  selectNode(addNode(graph.value, type, point))
}
function drop(event: DragEvent) {
  const type = event.dataTransfer?.getData('application/x-flow-node') as NodeType
  if (!nodeTypes.includes(type)) return
  const rect = (event.currentTarget as HTMLElement).getBoundingClientRect()
  insert(type, canvas.value?.flow()?._screenToWorld(event.clientX - rect.left, event.clientY - rect.top))
}
function move(node: GraphNode) {
  const target = graph.value.nodes.find(n => n.id === node.id)
  if (!target) return
  if (!selectedIds.value.includes(node.id)) selectNode(node.id)
  const dx = node.x - target.x
  const dy = node.y - target.y
  const ids = new Set(selectedIds.value)
  for (const member of graph.value.nodes) {
    if (!ids.has(member.id)) continue
    member.x += dx
    member.y += dy
  }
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
/**
 * Creates or updates the graph. A 412 means a public page shows this graph: ask, then resend
 * with `confirmPublic`. A 409 means someone else saved it first.
 */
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
  <Modal title="Cinematic Flow" class="graph-editor" @keydown="shortcut"
    @pointerdown="menu = undefined" @keydown.esc="menu && ($event.preventDefault(), menu = undefined)" :busy="busy" @cancel="close">
    <Modal v-if="labels" :title="labels.node ? 'Edit node' : 'Edit connection'" @cancel="labels = undefined">
      <form @submit.prevent="applyLabel">
        <label>Label<input v-model="labels.label" autofocus maxlength="240" :required="labels.node" @focus="($event.target as HTMLInputElement).select()" /></label>
        <label>Sublabel<input v-model="labels.sublabel" maxlength="240" /></label>
        <div class="dms-actions">
          <button type="button" @click="labels = undefined">Cancel</button>
          <button type="submit" class="primary" :disabled="labels.node && !labels.label.trim()">Apply</button>
        </div>
      </form>
    </Modal>
    <Modal v-if="confirming" title="Update public graph?" @cancel="confirming = false">
      <p>This graph appears on public pages. Guests will see your changes.</p>
      <div class="dms-actions">
        <button autofocus @click="confirming = false">Cancel</button>
        <button class="primary" @click="save(true)">Update public graph</button>
      </div>
    </Modal>
    <UnsavedChangesModal v-if="leaving" @stay="leaving = false" @discard="emit('close')" />
    <div v-if="menu" class="condition-menu" :style="{left: menu.left+'px', top: menu.top+'px'}" @pointerdown.stop>
      <button @click="setCondition(true)">True · Success</button>
      <button @click="setCondition(false)">False · Failure</button>
      <button @click="setCondition()">Use preview path</button>
    </div>
    <div class="flow-bar">
      <input v-model="name" aria-label="Graph name" placeholder="Graph name" maxlength="240" autofocus />
      <button :disabled="!undoStack.length" @click="undo">Undo</button>
      <button :disabled="!redoStack.length" @click="redo">Redo</button>
      <button :disabled="!selectedIds.length" title="Ctrl/Cmd + C" @click="copyNodes">Copy{{ selectedIds.length > 1 ? ' (' + selectedIds.length + ')' : '' }}</button>
      <button :disabled="!clipboard" title="Ctrl/Cmd + V" @click="pasteNodes">Paste</button>
      <button @click="canvas?.flow()?.zoomOut()" aria-label="Zoom out">−</button>
      <button @click="canvas?.flow()?.zoomIn()" aria-label="Zoom in">+</button>
      <button @click="canvas?.flow()?.fitView()">Fit to screen</button>
      <button :aria-expanded="properties" @click="properties = !properties"><PanelRight :size="16" />Properties</button>
      <button @click="close" :disabled="busy">Cancel</button>
      <button class="primary" @click="save()" :disabled="busy || !name.trim()">Save graph</button>
    </div>
    <p v-if="error" role="alert">{{ error }}</p>
    <ImportReport v-if="conversion" :conversion="conversion" />
    <div class="flow-layout" :class="{ compact: !properties }">
      <section class="palette">
        <label>Preview path<Select v-model="branch" :options="[{ value: 'success', label: 'Success' }, { value: 'failure', label: 'Failure' }]" /></label>
        <ol><li v-for="step in steps" :key="step.edge.id">{{ step.start }} ms · {{ step.edge.label || graph.nodes.find(n => n.id === step.edge.to)?.label }}</li></ol>
        <h3>Components</h3>
        <p>Ctrl/Cmd + click to toggle nodes, or Shift + drag empty space to select an area. Drag a selected node to move the selection. Copy and paste with Ctrl/Cmd + C and V.</p>
        <p>Double-click a node or connection to edit text. Drag square handles to resize a selected node. Click a node to send a packet one step. Drag a blue port to connect. Select a line and drag either square to reconnect. Right-click a condition to set its value.</p>
        <button v-for="type in nodeTypes" :key="type" draggable="true" @click="insert(type)"
          @dragstart="$event.dataTransfer?.setData('application/x-flow-node', type)">{{ type }}</button>
      </section>
      <GraphPlayer ref="canvas" :graph="graph" v-model:branch="branch" editable @dragover.prevent @drop.prevent="drop" :edge-id="edgeId" :node-id="selected" :node-ids="selectedIds" @resize="resize" @edit-label="editLabel"
        @connect="selectEdge(connect(graph, $event.from, $event.to, $event.fromPort, $event.toPort))"
        @select="selectNode" @box-select="selectNodes" @edge="selectEdge" @reconnect="reconnect" @condition="openCondition" @move="move" />
      <Properties v-show="properties" v-model="graph" :selected="selected" @update:selected="selectNode" :edge-id="edgeId" @update:edge-id="selectEdge" />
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
.flow-layout.compact { grid-template-columns: 10rem minmax(0,1fr); }
.condition-menu { position: fixed; z-index: 5; padding: .35rem; border-radius: .65rem; border: 1px solid var(--line); background: var(--paper); box-shadow: 0 .5rem 2rem #10284830; }
.condition-menu button { width: 100%; font-size: .875rem; }
@media (max-width: 48rem) {
  .flow-layout { display: flex; flex-direction: column; overflow: auto; }
  .flow-layout .palette, .flow-layout .properties { overflow: visible; min-height: auto; }
  .graph-editor .palette button { width: auto; display: inline-flex; }
}
</style>
