<script setup lang="ts">
import { ref, shallowRef } from 'vue'
import Modal from '../../../shared/Modal.vue'
import { FILE_LIMIT, readDiagram, type Diagram } from './readDiagram'
import { mapCells, type Conversion } from './mapCells'

const emit = defineEmits<{ close: []; ready: [conversion: Conversion] }>()
const pages = shallowRef<Diagram[]>([])
const error = ref('')
const busy = ref(false)
async function openFile(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  pages.value = []
  error.value = ''
  busy.value = true
  try {
    if (!/\.(drawio|xml)$/i.test(file.name) || file.size > FILE_LIMIT) throw new Error('Choose a .drawio or .xml file up to 5 MiB.')
    pages.value = readDiagram(await file.text())
  } catch (e) { error.value = (e as Error).message }
  finally { input.value = ''; busy.value = false }
}
function convert() {
  try {
    const model = pages.value[0]?.model
    if (!model) throw new Error('No diagram model found.')
    emit('ready', mapCells(model))
  } catch (e) { error.value = (e as Error).message }
}
</script>
<template>
  <Modal title="Import draw.io" @cancel="emit('close')">
    <input aria-label="Diagram file" type="file" accept=".drawio,.xml" :disabled="busy" @change="openFile" />
    <p v-if="error" role="alert">{{ error }}</p>
    <div class="dms-actions">
      <button @click="emit('close')">Cancel</button>
      <button class="primary" :disabled="!pages.length || busy" @click="convert">Preview</button>
    </div>
  </Modal>
</template>
