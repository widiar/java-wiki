<script setup lang="ts">
import Select from '../../../shared/Select.vue'
import { ref, shallowRef } from 'vue'
import Modal from '../../../shared/Modal.vue'
import { FILE_LIMIT, readDiagram, type Diagram } from './readDiagram'
import { decodePage } from './decodePage'
import { mapCells, type Conversion } from './mapCells'

const props = defineProps<{ xml?: string }>()
const emit = defineEmits<{ close: []; ready: [conversion: Conversion] }>()
const pages = shallowRef<Diagram[]>([])
const selected = ref(0)
const error = ref('')
const busy = ref(false)
if (props.xml !== undefined) {
  try { pages.value = readDiagram(props.xml) }
  catch (e) { error.value = (e as Error).message }
}
async function openFile(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  selected.value = 0
  pages.value = []
  error.value = ''
  busy.value = true
  try {
    if (!/\.(drawio|xml)$/i.test(file.name) || file.size > FILE_LIMIT) throw new Error('Choose a .drawio or .xml file up to 5 MiB.')
    pages.value = readDiagram(await file.text())
  } catch (e) { error.value = (e as Error).message }
  finally { input.value = ''; busy.value = false }
}
async function convert() {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    const model = await decodePage(pages.value[selected.value])
    emit('ready', mapCells(model))
  } catch (e) { error.value = (e as Error).message }
  finally { busy.value = false }
}
</script>
<template>
  <Modal title="Import draw.io" @cancel="emit('close')">
    <input v-if="xml === undefined" aria-label="Diagram file" type="file" accept=".drawio,.xml" :disabled="busy" @change="openFile" />
    <label v-if="pages.length > 1">Choose one of {{ pages.length }} diagram pages
      <Select v-model="selected" :disabled="busy" :options="pages.map((page, i) => ({ value: i, label: page.name }))" />
    </label>
    <p v-if="error" role="alert">{{ error }}</p>
    <div class="dms-actions">
      <button @click="emit('close')">Cancel</button>
      <button class="primary" :disabled="!pages.length || busy" @click="convert">Preview</button>
    </div>
  </Modal>
</template>
