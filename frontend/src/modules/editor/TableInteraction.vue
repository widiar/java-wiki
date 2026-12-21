<script setup lang="ts">
import { ref, shallowRef, watch } from 'vue'
import type { Editor } from '@tiptap/vue-3'
import { CellSelection } from '@tiptap/pm/tables'
import { edge, resize } from './tableSize'
import CellColorsDialog from './CellColorsDialog.vue'
import TableMenu from './TableMenu.vue'

const props = defineProps<{ editor?: Editor; enabled: boolean }>()
const menu = ref<{ x: number; y: number }>()
const coloring = ref(false)
const cursor = ref('')
type Hit = NonNullable<ReturnType<typeof edge>>
const drag = shallowRef<{ hit: Hit; start: number; size: number; box: DOMRect; pointer: number; cross: number }>()
const size = ref(0)

/** Starts dragging a row or column divider (see tableSize.edge). */
function down(event: PointerEvent) {
  if (!props.enabled || event.button !== 0) return
  const hit = edge(event)
  if (!hit) return
  event.preventDefault()
  event.stopPropagation()
  const { table, index, cols, row } = hit
  const box = (row ? table.rows[index] : cols[index]).getBoundingClientRect()
  size.value = Math.round(row ? box.height : box.width)
  drag.value = { hit, box, start: row ? event.clientY : event.clientX, size: size.value, pointer: event.pointerId, cross: row ? event.clientX : event.clientY }
  const host = event.currentTarget as HTMLElement
  host.setPointerCapture(event.pointerId)
}
/** While dragging: live size preview (min 24 px row, 40 px column). Otherwise: resize cursor on dividers. */
function move(event: PointerEvent) {
  if (!props.enabled) return
  const d = drag.value
  if (d) {
    const delta = (d.hit.row ? event.clientY : event.clientX) - d.start
    size.value = Math.max(d.hit.row ? 24 : 40, Math.round(d.size + delta))
    return
  }
  const hit = edge(event)
  cursor.value = hit ? (hit.row ? 'row-resize' : 'col-resize') : ''
}
/** Ends the drag and writes the new size to the document if it changed. */
function up(event: PointerEvent) {
  const d = drag.value
  if (!d || d.pointer !== event.pointerId) return
  move(event)
  drag.value = undefined
  if (props.editor && d.size !== size.value) resize(props.editor, d.hit, size.value)
}

/**
 * Right-click on a cell opens the table menu. The cell is selected first, unless it is already
 * part of a multi-cell selection (so merge/split work on that selection).
 */
function context(event: MouseEvent) {
  const editor = props.editor
  const cell = event.target instanceof Element && event.target.closest('td,th')
  if (!props.enabled || !editor?.isEditable || !cell || !editor.view.dom.contains(cell)) return
  event.preventDefault()
  const pos = editor.view.posAtDOM(cell, 0) - 1
  const selection = editor.state.selection
  let selected = false
  if (selection instanceof CellSelection) selection.forEachCell((_, p) => { if (p === pos) selected = true })
  if (!selected) editor.commands.setTextSelection(pos + 2)
  if (editor.isActive('table')) menu.value = { x: event.clientX, y: event.clientY }
}
watch(() => props.enabled && props.editor, (editor, _, cleanup) => {
  const reset = () => { coloring.value = false; drag.value = undefined; menu.value = undefined; cursor.value = '' }
  reset()
  if (!editor) return
  editor.on('update', reset)
  cleanup(() => editor.off('update', reset))
}, { immediate: true })
</script>

<template>
  <div :style="{ cursor }" @pointerdown.capture="down" @pointermove="move" @pointerup="up"
    @lostpointercapture="drag = undefined" @pointercancel="drag = undefined"
    @mousedown.capture="e => { if (enabled && e.button === 2 && (e.target as Element).closest('.selectedCell')) e.preventDefault() }"
    @contextmenu="context">
    <slot />
    <div v-if="drag" class="size-guide" :style="drag.hit.row
      ? { top: drag.box.top + size + 'px', left: drag.box.left + 'px', width: drag.box.width + 'px', height: '2px' }
      : { left: drag.box.left + size + 'px', top: drag.box.top + 'px', height: drag.box.height + 'px', width: '2px' }">
      <span :style="drag.hit.row ? { left: (drag.cross - drag.box.left) + 'px', bottom: '4px' }
        : { right: '4px', top: (drag.cross - drag.box.top) + 'px' }">{{ size }} px</span>
    </div>
    <TableMenu v-if="menu && editor" :editor="editor" v-bind="menu" @close="menu = undefined"
      @colors="menu = undefined; coloring = true" />
    <CellColorsDialog v-if="coloring && editor" :editor="editor" @close="coloring = false" />
  </div>
</template>

<style scoped>
.size-guide { position: fixed; pointer-events: none; background: var(--accent); z-index: 50; }
.size-guide span { position: absolute; white-space: nowrap; padding: .25rem .5rem;
  background: var(--accent); color: var(--paper); border-radius: .35rem; font-size: .8rem; }
</style>
