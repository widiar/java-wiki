<script setup lang="ts">
import { onMounted, onUnmounted, ref, watch } from 'vue'
import { mountFlow, type Reconnect } from './engine'
import type { Graph, GraphNode, Port } from './graphModel'

const props = defineProps<{ graph: Graph; editable?: boolean; edgeId?: string; nodeId?: string; nodeIds?: string[] }>()
const emit = defineEmits<{ editLabel: [id: string]; resize: [node: GraphNode]; edge: [id?: string]; reconnect: [change: Reconnect]; trigger: [id: string]; condition: [id: string, event: MouseEvent]; select: [id: string, toggle: boolean]; boxSelect: [ids: string[]]; move: [node: GraphNode]; connect: [edge: { from: string; to: string; fromPort?: Port; toPort?: Port }] }>()
const host = ref<HTMLElement>()
let engine: ReturnType<typeof mountFlow> | undefined
let clickTimer: number | undefined
let observer: MutationObserver | undefined
onMounted(() => {
  const el = host.value!
  engine = mountFlow(el, props.graph, props.editable ? {
    onBoxSelect: ids => { window.clearTimeout(clickTimer); emit('boxSelect', ids) },
    onMove: node => emit('move', node), onNodeClick: (node, event) => {
      const toggle = event.ctrlKey || event.metaKey
      emit('select', node.id, toggle)
      window.clearTimeout(clickTimer)
      if (toggle) return
      clickTimer = window.setTimeout(() => emit('trigger', node.id), 300)
    },
    onResize: node => emit('resize', node),
    onEdit: id => { window.clearTimeout(clickTimer); emit('editLabel', id) },
    onEdge: id => emit('edge', id), onReconnect: change => emit('reconnect', change),
    onConnect: edge => emit('connect', edge),
  } : undefined)
  engine.flow.selectedNodes = new Set(props.nodeIds)
  engine.flow.selectedNode = props.nodeId
  engine.flow.selectedEdge = props.edgeId
  if (props.editable) engine.flow.canvas.tabIndex = 0
  const shell = el.closest<HTMLElement>('[data-theme]')
  if (shell) {
    observer = new MutationObserver(() => engine?.theme(shell.dataset.theme === 'dark'))
    observer.observe(shell, { attributeFilter: ['data-theme'] })
  }
})
// Read-only navigation changes the camera only. A drag must not trigger node playback.
let drag: { id: number; x: number; y: number; cx: number; cy: number } | undefined
let moved = false
function startPan(event: PointerEvent) {
  if (props.editable || !engine || event.button !== 0 || !event.isPrimary) return
  moved = false
  const camera = engine.flow.camera
  drag = { id: event.pointerId, x: event.clientX, y: event.clientY, cx: camera.x, cy: camera.y }
  engine.flow.canvas.setPointerCapture(event.pointerId)
}
function pan(event: PointerEvent) {
  if (!engine || !drag || event.pointerId !== drag.id) return
  const dx = event.clientX - drag.x
  const dy = event.clientY - drag.y
  if (!moved && Math.hypot(dx, dy) < 4) return
  moved = true
  const camera = engine.flow.camera
  camera.x = camera.targetX = drag.cx - dx / camera.scale
  camera.y = camera.targetY = drag.cy - dy / camera.scale
}
function endPan(event: PointerEvent) {
  if (event.pointerId === drag?.id) drag = undefined
}
function wheel(event: WheelEvent) {
  if (props.editable || !engine || !(event.ctrlKey || event.metaKey) || !event.deltaY) return
  event.preventDefault()
  if (event.deltaY < 0) engine.flow.zoomIn()
  else engine.flow.zoomOut()
}
function hit(event: MouseEvent) {
  if (event.type === 'click' && !props.editable && moved) return
  const flow = engine?.flow
  if (!flow) return
  const rect = flow.canvas.getBoundingClientRect()
  const p = flow._screenToWorld(event.clientX - rect.left, event.clientY - rect.top)
  const node = flow._findNodeAt(p.x, p.y)
  if (!node) return
  if (!props.editable && event.type === 'click') emit('trigger', node.id)
  if (event.type === 'contextmenu' && node.type === 'conditional') {
    event.preventDefault()
    emit('condition', node.id, event)
  }
}
watch(() => props.nodeIds, ids => { if (engine) engine.flow.selectedNodes = new Set(ids) })
watch(() => props.nodeId, id => { if (engine) engine.flow.selectedNode = id })
watch(() => props.edgeId, id => { if (engine) engine.flow.selectedEdge = id })
watch(() => props.graph, graph => {
  const flow = engine?.flow
  if (!flow) return
  const camera = { ...flow.camera }
  flow.loadJSON(graph)
  Object.assign(flow.camera, camera)
}, { deep: true })
onUnmounted(() => { window.clearTimeout(clickTimer); observer?.disconnect(); engine?.destroy() })
defineExpose({ flow: () => engine?.flow })
</script>
<template>
  <div ref="host" :class="{ navigable: !editable }" @wheel="wheel"
    @pointerdown="startPan" @pointermove="pan" @pointerup="endPan" @pointercancel="endPan" @lostpointercapture="endPan"
    @click="hit" @contextmenu="hit" class="flow-canvas" role="img" aria-label="Flow diagram"></div>
</template>
<style scoped>
.navigable { touch-action:none; cursor:grab; user-select:none; }
.navigable:active { cursor:grabbing; }
.flow-canvas { width: 100%; height: 100%; min-height: 16rem; overflow: hidden; border-radius: .6rem; }
</style>
