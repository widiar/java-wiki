<script setup lang="ts">
import { onBeforeUnmount, ref, shallowRef, watch } from 'vue'
import type { Editor } from '@tiptap/vue-3'
import { Plus } from '@lucide/vue'

const props = defineProps<{ editor?: Editor; enabled: boolean }>()
const host = ref<HTMLElement>()
type Gap = { label: string; cell: HTMLTableCellElement; row: boolean; left: number; top: number }
const gaps = shallowRef<Gap[]>([])
let active: HTMLTableElement | null = null
let observer: ResizeObserver | undefined

function clear() {
  observer?.disconnect()
  active = null
  gaps.value = []
}

function measure() {
  if (!active || !host.value?.contains(active)) return clear()
  const origin = host.value.getBoundingClientRect()
  const box = active.getBoundingClientRect()
  const rows = Array.from(active.rows)
  const columns = Array.from(rows[0]?.cells ?? [])
  gaps.value = [
    ...rows.slice(1).map((tr, index) => ({
      label: 'Insert row before row ' + (index + 2), cell: tr.cells[0]!, row: true,
      left: box.left - origin.left - 7, top: tr.getBoundingClientRect().top - origin.top,
    })),
    ...columns.slice(1).map((cell, index) => ({
      label: 'Insert column before column ' + (index + 2), cell, row: false,
      left: cell.getBoundingClientRect().left - origin.left, top: box.top - origin.top - 7,
    })),
  ]
}

function show(target: EventTarget | null) {
  if (!props.enabled || !(target instanceof Element) || target.closest('.gap-add')) return
  const table = target.closest('table')
  if (table === active) return
  clear()
  if (!table) return
  active = table
  measure()
  if (typeof ResizeObserver !== 'undefined') {
    observer ??= new ResizeObserver(measure)
    observer.observe(table)
    observer.observe(host.value!)
  }
}

function insert(gap: Gap) {
  const editor = props.editor
  if (!editor?.isEditable || !editor.view.dom.contains(gap.cell)) return
  const pos = editor.view.posAtDOM(gap.cell, 0) + 1
  const chain = editor.chain().focus().setTextSelection(pos)
  if (gap.row) chain.addRowBefore().run()
  else chain.addColumnBefore().run()
}

watch(() => props.enabled && props.editor, (editor, _, cleanup) => {
  clear()
  if (!editor) return
  function selected() {
    if (editor) show(editor.view.domAtPos(editor.state.selection.from).node.parentElement)
  }
  editor.on('selectionUpdate', selected)
  editor.on('update', measure)
  cleanup(() => {
    editor.off('selectionUpdate', selected)
    editor.off('update', measure)
  })
}, { immediate: true })
onBeforeUnmount(clear)
</script>

<template>
  <div ref="host" class="table-host" @pointerover="show($event.target)" @pointerleave="clear">
    <slot />
    <button v-for="gap in gaps" :key="gap.label" type="button" class="gap-add"
      :aria-label="gap.label" :title="gap.label" :style="{ left: gap.left + 'px', top: gap.top + 'px' }"
      @mousedown.prevent @click="insert(gap)"><Plus :size="14" aria-hidden="true" /></button>
  </div>
</template>

<style>
.table-host { position: relative; }
.table-host .tiptap[contenteditable=true] table { margin-block: 1.5rem; }
.workspace .table-host .gap-add {
  position: absolute; transform: translate(-50%, -50%); width: 22px; height: 22px; padding: 0;
  justify-content: center; border: 1px solid var(--line); border-radius: 50%;
  background: var(--tint); color: var(--accent); box-shadow: 0 1px 3px #10284824;
}
.workspace .table-host .gap-add:is(:hover,:focus-visible) { background: var(--accent); color: var(--paper); }
</style>
