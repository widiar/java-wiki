<script setup lang="ts">
import Select from '../../shared/Select.vue'
import { computed, nextTick, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import { Play, Pause, RotateCcw, Maximize, Minimize, Minus, Plus, Scan } from '@lucide/vue'
import type { Graph } from './graphModel'
import { schedule, type Branch } from './simulation'
import GraphCanvas from './GraphCanvas.vue'

defineOptions({ inheritAttrs: false })
const props = defineProps<{ graph: Graph; editable?: boolean }>()
const branch = defineModel<Branch>('branch', { default: 'success' })
const source = ref<string>()
const emit = defineEmits<{ condition: [id: string, event: MouseEvent] }>()
// A missing entry uses the saved condition. An explicit undefined follows the playback path.
const overrides = ref(new Map<string, boolean | undefined>())
const preview = computed(() => {
  const graph = props.graph
  if (props.editable || !overrides.value.size) return graph
  return { ...graph, nodes: graph.nodes.map(node => overrides.value.has(node.id)
    ? { ...node, condition: overrides.value.get(node.id) } : node) }
})
const timeline = computed(() => schedule(preview.value, branch.value, source.value))
const menu = ref<{ id: string; left: number; top: number }>()
const popup = ref<HTMLElement>()
const condition = computed(() => preview.value.nodes.find(n => n.id === menu.value?.id)?.condition)
async function openCondition(id: string, event: MouseEvent) {
  if (props.editable) return emit('condition', id, event)
  const bounds = player.value!.getBoundingClientRect()
  menu.value = { id, left: 0, top: 0 }
  await nextTick()
  if (!popup.value || !menu.value) return
  menu.value.left = Math.max(0, Math.min(event.clientX - bounds.left, bounds.width - popup.value.offsetWidth))
  menu.value.top = Math.max(0, Math.min(event.clientY - bounds.top, bounds.height - popup.value.offsetHeight))
  popup.value.querySelector<HTMLButtonElement>('[aria-pressed=true]')?.focus({ preventScroll: true })
}
function setCondition(value: boolean | undefined | 'saved') {
  if (!menu.value) return
  const id = menu.value.id
  const previous = condition.value
  if (value === 'saved') overrides.value.delete(id)
  else if (value !== previous) overrides.value.set(id, value)
  const changed = condition.value !== previous
  menu.value = undefined
  if (!changed) return
  const restart = playing.value
  reset()
  if (restart) play()
}
function dismiss(event: Event) {
  if (menu.value && !popup.value?.contains(event.target as Node)) menu.value = undefined
}
watch(() => props.graph, () => { overrides.value.clear(); menu.value = undefined })
watch(menu, (value, _, cleanup) => {
  if (!value) return
  document.addEventListener('pointerdown', dismiss, true)
  cleanup(() => document.removeEventListener('pointerdown', dismiss, true))
})
/** Plays only the edges leaving node `id` (click on a node in the player). */
function trigger(id: string) {
  reset()
  source.value = id
  if (timeline.value.length) play()
  else source.value = undefined
}
const canvas = ref<InstanceType<typeof GraphCanvas>>()
const flow = () => canvas.value?.flow?.()
defineExpose({ flow })
const player = ref<HTMLElement>()
const fullscreen = ref(false)
const expanded = ref(false)
function fullscreenChanged() {
  const active = document.fullscreenElement === player.value
  if (active === fullscreen.value) return
  fullscreen.value = active
  flow()?.fitView(false)
}
async function toggleFullscreen() {
  if (fullscreen.value) return document.exitFullscreen()
  if (!expanded.value && player.value?.requestFullscreen) {
    try { await player.value.requestFullscreen(); return } catch { /* Use the in-page view. */ }
  }
  expanded.value = !expanded.value
  await nextTick()
  flow()?.fitView(false)
}
onMounted(() => document.addEventListener('fullscreenchange', fullscreenChanged))
onBeforeUnmount(() => document.removeEventListener('fullscreenchange', fullscreenChanged))
const playing = ref(false)
let frame = 0
let time = 0
let previous = 0
let cursor = 0
let packet: { progress: number } | undefined
function pause() {
  cancelAnimationFrame(frame)
  playing.value = false
}
function reset() {
  pause()
  source.value = undefined
  const engine = flow()
  if (engine) engine.packets = []
  time = cursor = 0
  packet = undefined
}
/**
 * Animation frame: advances the clock, skips finished steps and moves a single packet along the
 * current step's edge. Stops and resets after the last step.
 */
function tick(now: number) {
  const engine = flow()
  if (!playing.value || !engine) return
  time += Math.max(0, now - previous)
  previous = now
  const steps = timeline.value
  while (steps[cursor] && time >= steps[cursor].end) {
    cursor++
    packet = undefined
    engine.packets = []
  }
  const step = steps[cursor]
  if (!step) return reset()
  if (time >= step.start) {
    if (!packet) {
      const edge = engine.edges.find(e => e.id === step.edge.id)
      if (!edge) return reset()
      packet = { progress: 0 }
      engine.packets = [Object.assign(packet, { edge, speed: 0, colorKey: step.edge.color, trail: [] })]
    }
    packet.progress = Math.min(.999, (time - step.start) / (step.end - step.start))
  }
  frame = requestAnimationFrame(tick)
}
function play() {
  if (!timeline.value.length || playing.value) return
  previous = performance.now()
  playing.value = true
  frame = requestAnimationFrame(tick)
}
watch([() => props.graph, branch], reset, { deep: true })
onBeforeUnmount(reset)
</script>
<template>
  <div ref="player" class="flow-player" :class="{ expanded }" @keydown.esc="expanded && toggleFullscreen()">
    <GraphCanvas ref="canvas" :graph="preview" @condition="openCondition" :editable="editable" v-bind="$attrs" @trigger="trigger" />
    <div v-if="menu" ref="popup" class="reader-condition" role="group" aria-label="Preview condition"
      :style="{ left: menu.left + 'px', top: menu.top + 'px' }" @keydown.esc.stop.prevent="menu = undefined">
      <button type="button" :aria-pressed="condition === true" @click="setCondition(true)">True · Success</button>
      <button type="button" :aria-pressed="condition === false" @click="setCondition(false)">False · Failure</button>
      <button type="button" :aria-pressed="condition === undefined" @click="setCondition(undefined)">Use playback path</button>
      <button v-if="overrides.has(menu.id)" type="button" @click="setCondition('saved')">Restore saved state</button>
    </div>
    <div class="tools">
      <button v-if="playing" aria-label="Pause" @click="pause"><Pause :size="16" />Pause</button>
      <button v-else aria-label="Play" :disabled="!timeline.length" @click="play"><Play :size="16" />Play</button>
      <button aria-label="Reset" @click="reset"><RotateCcw :size="16" />Reset</button>
      <Select v-if="!editable" class="playback-path" v-model="branch" label="Playback path" :options="[{ value: 'success', label: 'Success' }, { value: 'failure', label: 'Failure' }]" />
      <div v-if="!editable" class="view-controls" role="group" aria-label="Flow view">
        <button type="button" aria-label="Zoom out" title="Zoom out" @click="flow()?.zoomOut()"><Minus :size="16" /></button>
        <button type="button" aria-label="Zoom in" title="Zoom in" @click="flow()?.zoomIn()"><Plus :size="16" /></button>
        <button type="button" aria-label="Fit to screen" title="Fit to screen" @click="flow()?.fitView()"><Scan :size="16" /></button>
        <button type="button" :aria-label="fullscreen || expanded ? 'Exit fullscreen' : 'Fullscreen'" title="Fullscreen" @click="toggleFullscreen">
          <component :is="fullscreen || expanded ? Minimize : Maximize" :size="16" />
        </button>
      </div>
      <small v-if="!timeline.length">No steps on this path</small>
    </div>
  </div>
</template>
<style scoped>
.flow-player:not(.expanded) { position:relative; }
.reader-condition { position:absolute; z-index:5; display:grid; gap:.15rem; max-height:100%; overflow:auto; background:var(--paper); padding:.35rem; border:1px solid var(--line); border-radius:.65rem; box-shadow:0 .5rem 2rem #10284830; }
.reader-condition button { justify-content:flex-start; font-size:.875rem; }
.reader-condition button[aria-pressed=true] { background:var(--tint); color:var(--accent); font-weight:600; }
.flow-player:fullscreen,.flow-player.expanded { background:var(--paper); height:100dvh; width:100%; }
.flow-player.expanded { position:fixed; inset:0; z-index:1000; }
.view-controls { display:flex; align-items:center; margin-left:auto; gap:.15rem; }
.view-controls button { padding:.45rem; }
.flow-player:has(.view-controls) { grid-template-rows:minmax(0,1fr) auto; }
.flow-player:has(.view-controls) :deep(.flow-canvas) { min-height:0; }
.flow-player { display: grid; min-width: 0; grid-template-rows: minmax(16rem,1fr) auto; min-height: 19rem; }
.flow-player .tools { background: var(--panel); padding-inline: .5rem; border-radius: .5rem; }
/* The playback controls sit at the clipped bottom edge of the embed. */
.playback-path :deep([role=listbox]) { top: auto; bottom: calc(100% + .25rem); }
</style>
