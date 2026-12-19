<script setup lang="ts">
import TableInteraction from './TableInteraction.vue'
import { ref, shallowRef, watch } from 'vue'
import type { Editor } from '@tiptap/vue-3'
import { insertAxis } from './tableInsert'
import { Plus } from '@lucide/vue'

const props = defineProps<{ editor?: Editor; enabled: boolean }>()
const host = ref<HTMLElement>()
type Gap = { label: string; table: HTMLTableElement; index: number; row: boolean; left: number; top: number }
const gap = shallowRef<Gap>()

function clear() {
  gap.value = undefined
}

/**
 * Shows a "+" button when the pointer is near a row border on the table's left edge or a
 * column border on its top edge. Clicking it inserts a row/column at that gap.
 */
function hover(event: PointerEvent) {
  if (!props.enabled || !host.value) return clear()
  if (event.target instanceof Element && event.target.closest('.gap-add')) return
  if (event.buttons) return clear()
  const { clientX: x, clientY: y } = event
  const origin = host.value.getBoundingClientRect()
  for (const table of host.value.querySelectorAll('table')) {
    const box = table.getBoundingClientRect()
    if (x < box.left - 23 || y < box.top - 23 || x > box.right + 10 || y > box.bottom + 10) continue
    if (x <= box.left + 9) {
      // Find the nearest row edge without measuring every row in a large import.
      let low = 0
      let high = table.rows.length
      while (low < high) {
        const mid = Math.floor((low + high) / 2)
        const bottom = table.rows[mid].getBoundingClientRect().bottom
        if (bottom < y - 9) { low = mid + 1; continue }
        if (bottom > y + 9) { high = mid; continue }
        const index = mid + 1
        gap.value = { table, row: true, index, left: box.left - origin.left - 7, top: bottom - origin.top,
          label: index === table.rows.length ? 'Append row' : 'Insert row before row ' + (index + 1) }
        return
      }
    }
    if (y <= box.top + 9) {
      const cols = table.querySelectorAll(':scope > colgroup > col')
      for (let index = 1; index <= cols.length; index++) {
        const right = cols[index - 1].getBoundingClientRect().right
        if (Math.abs(x - right) > 9) continue
        gap.value = { table, row: false, index, left: right - origin.left, top: box.top - origin.top - 7,
          label: index === cols.length ? 'Append column' : 'Insert column before column ' + (index + 1) }
        return
      }
    }
  }
  clear()
}

function insert() {
  if (!gap.value || !props.editor) return
  const { table, row, index } = gap.value
  clear()
  insertAxis(props.editor, table, row, index)
}

watch(() => props.enabled && props.editor, (editor, _, cleanup) => {
  clear()
  if (!editor) return
  editor.on('update', clear)
  cleanup(() => editor.off('update', clear))
}, { immediate: true })
</script>

<template>
  <div ref="host" class="table-host" @pointermove="hover" @pointerleave="clear">
    <TableInteraction :editor="editor" :enabled="enabled"><slot /></TableInteraction>
    <button v-if="gap" type="button" class="gap-add"
      :aria-label="gap.label" :title="gap.label" :style="{ left: gap.left + 'px', top: gap.top + 'px' }"
      @mousedown.prevent @click="insert"><Plus :size="14" aria-hidden="true" /></button>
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
