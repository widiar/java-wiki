<script setup lang="ts">
import { ref } from 'vue'
import type { Editor } from '@tiptap/vue-3'
import Modal from '../../shared/Modal.vue'
import { areas, ink, type Area } from './tableColors'

const props = defineProps<{ editor: Editor }>()
const emit = defineEmits<{ close: [] }>()
const original = props.editor.getAttributes('table')
const colors = ref<Record<Area, string | null>>({
  header: original.headerColor, body: original.bodyColor, border: original.borderColor,
})
const labels = { header: 'Header', body: 'Body', border: 'Borders' }
const defaults = { header: '#deecff', body: '#ffffff', border: '#53647a' }
function apply() {
  const attrs = Object.fromEntries(areas.map(area => [area + 'Color', colors.value[area]]))
  props.editor.chain().focus().updateAttributes('table', attrs).run()
  emit('close')
}
</script>

<template>
  <Modal title="Table colors" @cancel="emit('close')">
    <form class="table-colors" @submit.prevent="apply">
      <div class="preview" aria-hidden="true" :style="{ background: colors.border || 'var(--muted)' }">
        <span v-for="(text, i) in ['A', 'B', 'C', '1', '2', '3']" :key="text"
          :style="i < 3 ? { background: colors.header || 'var(--tint)', color: colors.header ? ink(colors.header) : '' }
            : { background: colors.body || 'var(--paper)', color: colors.body ? ink(colors.body) : '' }">{{ text }}</span>
      </div>
      <div v-for="area in areas" :key="area" class="color-row">
        <label>{{ labels[area] }}
          <input type="color" :value="colors[area] || defaults[area]"
            @input="colors[area] = ($event.target as HTMLInputElement).value" />
        </label>
        <button type="button" :aria-label="'Reset ' + labels[area]" :disabled="!colors[area]" @click="colors[area] = null">Reset</button>
      </div>
      <div class="dms-actions">
        <button type="button" @click="emit('close')">Cancel</button>
        <button class="primary">Apply</button>
      </div>
    </form>
  </Modal>
</template>

<style scoped>
.preview { display: grid; grid-template-columns: repeat(3, 1fr); padding: 1px; gap: 1px; margin-bottom: .75rem; }
.preview span { text-align: center; padding: .3rem; }
.color-row, .color-row label { display: flex; align-items: center; gap: .75rem; }
.color-row label { flex: 1; justify-content: space-between; }
.table-colors .color-row input[type=color] { width: 4rem; height: 2rem; padding: .15rem; cursor: pointer; }
</style>
