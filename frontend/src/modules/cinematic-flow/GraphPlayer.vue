<script setup lang="ts">
import Select from '../../shared/Select.vue'
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { Play, Pause, RotateCcw } from '@lucide/vue'
import type { Graph } from './graphModel'
import { schedule, type Branch } from './simulation'
import GraphCanvas from './GraphCanvas.vue'

defineOptions({ inheritAttrs: false })
const props = defineProps<{ graph: Graph; editable?: boolean }>()
const branch = defineModel<Branch>('branch', { default: 'success' })
const source = ref<string>()
const timeline = computed(() => schedule(props.graph, branch.value, source.value))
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
  <div class="flow-player">
    <GraphCanvas ref="canvas" :graph="graph" :editable="editable" v-bind="$attrs" @trigger="trigger" />
    <div class="tools">
      <button v-if="playing" aria-label="Pause" @click="pause"><Pause :size="16" />Pause</button>
      <button v-else aria-label="Play" :disabled="!timeline.length" @click="play"><Play :size="16" />Play</button>
      <button aria-label="Reset" @click="reset"><RotateCcw :size="16" />Reset</button>
      <Select v-if="!editable" class="playback-path" v-model="branch" label="Playback path" :options="[{ value: 'success', label: 'Success' }, { value: 'failure', label: 'Failure' }]" />
      <small v-if="!timeline.length">No steps on this path</small>
    </div>
  </div>
</template>
<style scoped>
.flow-player { display: grid; min-width: 0; grid-template-rows: minmax(16rem,1fr) auto; min-height: 19rem; }
.flow-player .tools { background: var(--panel); padding-inline: .5rem; border-radius: .5rem; }
/* The playback controls sit at the clipped bottom edge of the embed. */
.playback-path :deep([role=listbox]) { top: auto; bottom: calc(100% + .25rem); }
</style>
