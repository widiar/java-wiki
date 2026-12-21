<script setup lang="ts">
import { computed, ref, shallowRef } from 'vue'
import type { Editor } from '@tiptap/vue-3'
import type { Worksheet } from './excelLayout'
import Modal from '../../shared/Modal.vue'
import { insertSheet, pageSheets, readWorkbook, sheetIssue, workbook } from './excel'

const props = defineProps<{ editor: Editor; title: string; editing: boolean }>()
const emit = defineEmits<{ close: [] }>()
const tables = pageSheets(props.editor.state.doc)
const sheets = shallowRef<Worksheet[]>([])
const index = ref(0)
const current = computed(() => sheets.value[index.value])
const issue = computed(() => current.value ? current.value.issue || sheetIssue(current.value.data) : '')
const busy = ref(false)
const error = ref('')

async function choose(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  input.value = ''
  sheets.value = []
  index.value = 0
  error.value = ''
  if (!/\.xlsx$/i.test(file.name) || file.size > 5 * 1024 * 1024) {
    error.value = 'Choose an .xlsx file up to 5 MiB.'
    return
  }
  busy.value = true
  try {
    sheets.value = await readWorkbook(file)
    if (!sheets.value.length) error.value = 'No worksheets found.'
  } catch {
    error.value = 'Cannot read this workbook. Choose a valid, unprotected .xlsx file.'
  } finally { busy.value = false }
}

function insert() {
  if (current.value && insertSheet(props.editor, current.value.data, current.value.layout)) emit('close')
  else error.value = 'Unable to insert this table.'
}

async function download() {
  busy.value = true
  error.value = ''
  try {
    const file = await workbook(tables)
    await file.toFile((props.title.trim().replace(/[\\/:*?"<>|]/g, '-').slice(0, 100) || 'Wiki') + '.xlsx')
    emit('close')
  } catch {
    error.value = 'Unable to export the tables. Please try again.'
  } finally { busy.value = false }
}
</script>

<template>
  <Modal title="Excel" :busy="busy" @cancel="emit('close')">
    <template v-if="editing">
      <p>Import keeps cell values, merged cells, solid fills and font colors.</p>
      <label>Import a worksheet (.xlsx, up to 5 MiB)
        <input type="file" accept=".xlsx" :disabled="busy" @change="choose" />
      </label>
      <template v-if="current">
        <label>Worksheet
          <select v-model="index" :disabled="busy">
            <option v-for="(item, i) in sheets" :key="i" :value="i">{{ item.sheet }}</option>
          </select>
        </label>
        <p v-if="issue" role="alert">{{ issue }}</p>
        <p v-else>{{ current.data.length }} rows × {{ current.data[0].length }} columns. Save the page after inserting.</p>
      </template>
    </template>
    <p v-else>Choose Edit on the page to import a worksheet.</p>
    <p>{{ tables.length ? 'Export values only, one worksheet per table.' : 'No tables to export on this page.' }}</p>
    <p v-if="busy" role="status">Processing workbook…</p>
    <p v-if="error" role="alert">{{ error }}</p>
    <div class="dms-actions">
      <button :disabled="busy" @click="emit('close')">Cancel</button>
      <button :disabled="busy || !tables.length" @click="download">Export .xlsx</button>
      <button v-if="editing" class="primary" :disabled="busy || !current || !!issue" @click="insert">Insert table</button>
    </div>
  </Modal>
</template>
