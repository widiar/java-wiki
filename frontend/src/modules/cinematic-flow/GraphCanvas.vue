<script setup lang="ts">
import { onMounted, onUnmounted, ref, watch } from 'vue'
import { mountFlow } from './engine'
import type { Graph, GraphNode, Port } from './graphModel'

const props = defineProps<{ graph: Graph; editable?: boolean }>()
const emit = defineEmits<{ select: [id: string]; move: [node: GraphNode]; connect: [edge: { from: string; to: string; fromPort?: Port; toPort?: Port }] }>()
const host = ref<HTMLElement>()
let engine: ReturnType<typeof mountFlow> | undefined
let observer: MutationObserver | undefined
onMounted(() => {
  const el = host.value!
  engine = mountFlow(el, props.graph, props.editable ? {
    onMove: node => emit('move', node), onNodeClick: node => emit('select', node.id),
    onConnect: edge => emit('connect', edge),
  } : undefined)
  const shell = el.closest<HTMLElement>('[data-theme]')
  if (shell) {
    observer = new MutationObserver(() => engine?.theme(shell.dataset.theme === 'dark'))
    observer.observe(shell, { attributeFilter: ['data-theme'] })
  }
})
watch(() => props.graph, graph => {
  const flow = engine?.flow
  if (!flow) return
  const camera = { ...flow.camera }
  flow.loadJSON(graph)
  Object.assign(flow.camera, camera)
}, { deep: true })
onUnmounted(() => { observer?.disconnect(); engine?.destroy() })
defineExpose({ flow: () => engine?.flow })
</script>
<template><div ref="host" class="flow-canvas" role="img" aria-label="Flow diagram"></div></template>
<style scoped>
.flow-canvas { width: 100%; height: 100%; min-height: 16rem; overflow: hidden; border-radius: .6rem; }
</style>
