<script setup lang="ts">
import { ref } from 'vue'
import type { Editor } from '@tiptap/vue-3'
import { selectedRect } from '@tiptap/pm/tables'
import Modal from '../../shared/Modal.vue'
import { hasHeader } from './tableData'

const props = defineProps<{ editor: Editor }>()
const emit = defineEmits<{ close: [] }>()
const { table, tableStart, map } = selectedRect(props.editor.state)
const header = ref(hasHeader(table))
const column = ref(table.children.every((_, i) => table.nodeAt(map.map[i * map.width])?.type.name === 'tableHeader'))
const interactive = ref(header.value && !!table.attrs.interactive)
const sticky = ref(header.value && !!table.attrs.stickyHeader)
function apply() {
  const { state, view } = props.editor
  const tr = state.tr
  const seen = new Set<number>()
  map.map.forEach((offset, i) => {
    if (seen.has(offset)) return
    seen.add(offset)
    const firstRow = i < map.width, firstColumn = i % map.width === 0
    if (!firstRow && !firstColumn) return
    const cell = table.nodeAt(offset)!
    const type = (firstRow && header.value) || (firstColumn && column.value)
      ? state.schema.nodes.tableHeader : state.schema.nodes.tableCell
    if (type !== cell.type) tr.setNodeMarkup(tableStart + offset, type, cell.attrs)
  })
  tr.setNodeAttribute(tableStart - 1, 'interactive', header.value && interactive.value)
  tr.setNodeAttribute(tableStart - 1, 'stickyHeader', header.value && sticky.value)
  view.dispatch(tr)
  emit('close')
}
</script>
<template>
  <Modal title="Table settings" @cancel="emit('close')">
    <form class="table-settings" @submit.prevent="apply">
      <label><input v-model="header" type="checkbox" />Header row</label>
      <label><input v-model="column" type="checkbox" />Header column</label>
      <label><input v-model="sticky" :disabled="!header" type="checkbox" />Sticky header</label>
      <label><input v-model="interactive" :disabled="!header" type="checkbox" />Enable filter and sort</label>
      <small>{{ header ? 'Readers can change their own view without changing the saved rows.' : 'Enable the header row to use sticky headers, filters and sorting.' }}</small>
      <div class="dms-actions">
        <button type="button" @click="emit('close')">Cancel</button>
        <button class="primary">Apply</button>
      </div>
    </form>
  </Modal>
</template>
<style scoped>
.workspace .table-settings { display:grid; gap:.75rem; }
.table-settings label { display:flex; align-items:center; gap:.5rem; }
.table-settings small { color:var(--muted); }
</style>
