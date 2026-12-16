<script setup lang="ts">
import { onMounted, onUnmounted, ref, watch } from 'vue'
import { mountFlow, type Reconnect } from './engine'
import type { Graph, GraphNode, Port } from './graphModel'

const props = defineProps<{ graph: Graph; editable?: boolean; edgeId?: string; nodeId?: string }>()
const emit = defineEmits<{ editLabel: [id: string]; resize: [node: GraphNode]; edge: [id?: string]; reconnect: [change: Reconnect]; trigger: [id: string]; condition: [id: string, event: MouseEvent]; select: [id: string]; move: [node: GraphNode]; connect: [edge: { from: string; to: string; fromPort?: Port; toPort?: Port }] }>()
const host = ref<HTMLElement>()
let engine: ReturnType<typeof mountFlow> | undefined
let clickTimer: number | undefined
let observer: MutationObserver | undefined
onMounted(() => {
  const el = host.value!
  engine = mountFlow(el, props.graph, props.editable ? {
    onMove: node => emit('move', node), onNodeClick: node => {
      emit('select', node.id)
      window.clearTimeout(clickTimer)
      clickTimer = window.setTimeout(() => emit('trigger', node.id), 300)
    },
    onResize: node => emit('resize', node),
    onEdit: id => { window.clearTimeout(clickTimer); emit('editLabel', id) },
    onEdge: id => emit('edge', id), onReconnect: change => emit('reconnect', change),
    onConnect: edge => emit('connect', edge),
  } : undefined)
  engine.flow.selectedNode = props.nodeId
  engine.flow.selectedEdge = props.edgeId
  if (props.editable) engine.flow.canvas.tabIndex = 0
  const shell = el.closest<HTMLElement>('[data-theme]')
  if (shell) {
    observer = new MutationObserver(() => engine?.theme(shell.dataset.theme === 'dark'))
    observer.observe(shell, { attributeFilter: ['data-theme'] })
  }
})
function hit(event: MouseEvent) {
  const flow = engine?.flow
  if (!flow) return
  const rect = flow.canvas.getBoundingClientRect()
  const p = flow._screenToWorld(event.clientX - rect.left, event.clientY - rect.top)
  const node = flow._findNodeAt(p.x, p.y)
  if (!node) return
  if (!props.editable && event.type === 'click') emit('trigger', node.id)
  if (props.editable && event.type === 'contextmenu' && node.type === 'conditional') {
    event.preventDefault()
    emit('condition', node.id, event)
  }
}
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
<template><div ref="host" @click="hit" @contextmenu="hit" class="flow-canvas" role="img" aria-label="Flow diagram"></div></template>
<style scoped>
.flow-canvas { width: 100%; height: 100%; min-height: 16rem; overflow: hidden; border-radius: .6rem; }
</style>
