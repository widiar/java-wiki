<script setup lang="ts">
import { closeHistory } from '@tiptap/pm/history'
import { ref } from 'vue'
import type { Editor } from '@tiptap/vue-3'
import { selectedRect } from '@tiptap/pm/tables'
import Modal from '../../shared/Modal.vue'
import { ink } from './tableColors'

const { editor } = defineProps<{ editor: Editor }>()
const emit = defineEmits<{ close: [] }>()
const rect = selectedRect(editor.state)
const targets = rect.map.cellsInRect(rect).map(offset => ({
  pos: rect.tableStart + offset,
  node: rect.table.nodeAt(offset)!,
}))
const target = targets.length === 1 ? '1 selected cell' : targets.length + ' selected cells'

function field(key: 'cellFill' | 'cellInk', label: string, fallback: string) {
  const values = new Set<string | null>(targets.map(cell => cell.node.attrs[key]))
  const value = values.size === 1 ? [...values][0] : undefined
  return { key, label, fallback, value, original: value }
}
const fields = ref([field('cellFill', 'Background', '#ffffff'), field('cellInk', 'Text', '#000000')])
function apply() {
  const tr = closeHistory(editor.state.tr)
  for (const { pos, node: cell } of targets) {
    const attrs = { ...cell.attrs }
    let changed = false
    for (const { key, value, original } of fields.value) {
      if (value === undefined || value === original || attrs[key] === value) continue
      attrs[key] = value
      changed = true
    }
    if (changed) tr.setNodeMarkup(pos, undefined, attrs)
  }
  if (tr.docChanged) editor.view.dispatch(tr)
  emit('close')
  editor.commands.focus(undefined, { scrollIntoView: false })
}
</script>

<template>
  <Modal title="Cell colors" @cancel="emit('close')">
    <form class="cell-colors" @submit.prevent="apply">
      <div class="sample" :style="{ background: fields[0].value || 'var(--paper)',
        color: fields[1].value || (fields[0].value ? ink(fields[0].value) : 'var(--ink)') }">{{ target }}</div>
      <div v-for="field in fields" :key="field.key" class="field">
        <label>{{ field.label }}
          <small>{{ field.value === undefined ? 'Mixed' : field.value || 'Auto' }}</small>
          <input type="color" :aria-label="field.label" :value="field.value || field.fallback"
            @input="field.value = ($event.target as HTMLInputElement).value" />
        </label>
        <button type="button" :aria-label="'Reset ' + field.label" :disabled="field.value === null"
          @click="field.value = null">Reset</button>
      </div>
      <div class="dms-actions">
        <button type="button" @click="emit('close')">Cancel</button>
        <button class="primary" :disabled="!targets.length">Apply</button>
      </div>
    </form>
  </Modal>
</template>

<style scoped>
.sample { text-align:center; padding:.75rem; border:1px solid var(--line); border-radius:.5rem; margin-bottom:.5rem; }
.field, .field label { display:flex; align-items:center; gap:.75rem; }
.field label { flex:1; }
.field small { color:var(--muted); margin-left:auto; }
.cell-colors input[type=color] { width:3rem; height:2rem; padding:.1rem; cursor:pointer; }
</style>
