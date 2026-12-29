<script setup lang="ts">
import { computed, ref, watch, onMounted, onBeforeUnmount } from 'vue'
import { NodeViewWrapper, nodeViewProps } from '@tiptap/vue-3'
import { Maximize, Minimize, Minus, Plus, Scan } from '@lucide/vue'
import type { Preview } from './pages'
import { useViewport } from './useViewport'

const props = defineProps(nodeViewProps)
const options = props.extension.options
const editing = computed(() => !!options.editing?.())
const pages = computed<Preview[]>(() => props.node.attrs.pages ?? [])
const index = ref(0)
const selected = computed(() => pages.value[index.value])
const id = computed(() => selected.value?.id ?? props.node.attrs.id)
const viewer = ref<HTMLElement>()
const fullscreen = ref(false)
const expanded = ref(false)
const { stage, image, scale, x, y, reset, zoom, wheel, down, drag, up, key } = useViewport()
watch(() => props.node.attrs.id, () => { index.value = 0 })
watch(id, reset)
watch(editing, reset)
function changed() {
  fullscreen.value = document.fullscreenElement === viewer.value
  reset()
}
async function toggle() {
  if (fullscreen.value) return document.exitFullscreen()
  if (!expanded.value && viewer.value?.requestFullscreen) {
    try { await viewer.value.requestFullscreen(); return } catch { /* Use the in-page view. */ }
  }
  expanded.value = !expanded.value
  reset()
}
onMounted(() => document.addEventListener('fullscreenchange', changed))
onBeforeUnmount(() => document.removeEventListener('fullscreenchange', changed))
</script>

<template>
  <NodeViewWrapper as="figure" class="diagram" contenteditable="false">
    <div ref="viewer" class="viewer" :class="{ expanded }" @keydown.esc="expanded = false">
      <div ref="stage" class="stage" :class="{ reading: !editing, zoomed: scale > 1 }"
        :tabindex="editing ? undefined : 0" aria-label="Diagram. Ctrl + scroll to zoom, drag to pan."
        @wheel="!editing && wheel($event)" @keydown="!editing && key($event)"
        @pointerdown="!editing && down($event)" @pointermove="drag" @pointerup="up" @pointercancel="up" @lostpointercapture="up">
        <img :key="id" ref="image" loading="lazy" :draggable="editing" :src="options.previewUrl(id)"
          :style="{ transform: 'translate(' + x + 'px,' + y + 'px) scale(' + scale + ')' }"
          :alt="selected ? options.label + ' — ' + selected.name : options.label" />
      </div>
      <div v-if="pages.length > 1" class="diagram-pages" role="group" aria-label="Diagram pages"
        @mousedown.stop @click.stop @keydown.stop>
        <button v-for="(page, i) in pages" :key="i" type="button" :aria-pressed="i === index"
          @click="index = i">{{ page.name }}</button>
      </div>
      <div v-if="!editing" class="controls" role="group" aria-label="Diagram controls" @mousedown.stop @click.stop>
        <small>{{ options.label }}</small>
        <button type="button" aria-label="Zoom out" title="Zoom out" :disabled="scale <= 1" @click="zoom(.8)"><Minus :size="16" /></button>
        <output>{{ Math.round(scale * 100) }}%</output>
        <button type="button" aria-label="Zoom in" title="Zoom in" :disabled="scale >= 16" @click="zoom(1.25)"><Plus :size="16" /></button>
        <button type="button" aria-label="Fit diagram" title="Fit diagram" @click="reset"><Scan :size="16" /></button>
        <button type="button" :aria-label="fullscreen || expanded ? 'Exit fullscreen' : 'Fullscreen'" title="Fullscreen" @click="toggle">
          <component :is="fullscreen || expanded ? Minimize : Maximize" :size="16" />
        </button>
      </div>
    </div>
  </NodeViewWrapper>
</template>

<style scoped>
.viewer { border:1px solid var(--line); border-radius:.6rem; overflow:hidden; background:var(--paper); }
.viewer:fullscreen,.viewer.expanded { display:flex; flex-direction:column; border:0; border-radius:0; }
.viewer.expanded { position:fixed; inset:0; z-index:1000; }
.stage { display:grid; place-items:center; overflow:hidden; background:white; min-height:0; }
.stage.reading { touch-action:pan-y; user-select:none; }
.stage.zoomed { cursor:grab; touch-action:none; }
.stage.zoomed:active { cursor:grabbing; }
.stage:focus-visible { outline:2px solid var(--accent); outline-offset:-2px; }
.stage img { display:block; min-width:0; max-width:100%; max-height:65vh; object-fit:contain; }
.reading img { pointer-events:none; }
.viewer:is(:fullscreen,.expanded) .stage { flex:1; grid-template: minmax(0,1fr) / minmax(0,1fr); }
.viewer:is(:fullscreen,.expanded) img { width:100%; height:100%; max-height:100%; }
.controls,.diagram-pages { display:flex; align-items:center; border-top:1px solid var(--line); background:var(--panel); cursor:default; }
.controls { gap:.2rem; padding:.25rem .5rem; flex-wrap:wrap; justify-content:center; }
.controls small { color:var(--muted); margin-right:auto; }
.controls output { font-size:.8rem; font-variant-numeric:tabular-nums; min-width:3.4rem; }
.controls button { display:grid; place-items:center; padding:.45rem; }
.diagram-pages { overflow-x:auto; }
.diagram-pages button { flex:none; white-space:nowrap; padding:.6rem 1rem; border-radius:0; border-bottom:3px solid transparent; }
.diagram-pages button[aria-pressed=true] { background:var(--tint); border-bottom-color:var(--accent); color:var(--accent); font-weight:600; }
</style>
