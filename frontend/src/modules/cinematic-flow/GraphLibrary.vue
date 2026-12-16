<script setup lang="ts">
import { onMounted, ref } from 'vue'
import Modal from '../../shared/Modal.vue'
import { api, message } from '../wiki/api'
import ImportDialog from './converter/ImportDialog.vue'
import type { Conversion } from './converter/mapCells'
import GraphEditor from './GraphEditor.vue'
import type { SavedGraph } from './graphModel'

const props = defineProps<{ picking?: boolean; diagrams?: { xml: string; pos: number }[] }>()
const emit = defineEmits<{ close: []; saved: [graph: SavedGraph]; pick: [id: number]; convert: [index: number] }>()
const items = ref<Pick<SavedGraph, 'id' | 'name'>[]>([])
const selected = ref<SavedGraph>()
const importing = ref(false)
const conversion = ref<Conversion>()
function preview(value: Conversion) {
  selected.value = undefined
  conversion.value = value
  importing.value = false
  editing.value = true
}
const editing = ref(false)
const loading = ref(true)
const error = ref('')
onMounted(async () => {
  try { items.value = await api('graphs') }
  catch (e) { error.value = message(e) }
  finally { loading.value = false }
})
async function open(id?: number) {
  if (loading.value) return
  conversion.value = undefined
  if (props.picking && id) return emit('pick', id)
  error.value = ''
  loading.value = true
  try {
    selected.value = id ? await api<SavedGraph>('graphs/' + id) : undefined
    editing.value = true
  } catch (e) { error.value = message(e) }
  finally { loading.value = false }
}
</script>
<template>
  <ImportDialog v-if="importing" @close="importing = false" @ready="preview" />
  <GraphEditor v-else-if="editing" :conversion="conversion" :initial="selected" @saved="picking ? emit('pick', $event.id) : emit('saved', $event)" @close="editing = false" />
  <Modal v-else :title="picking ? 'Insert graph' : 'Cinematic Flow'" @cancel="emit('close')">
    <p v-if="loading" role="status">Loading graphs…</p>
    <p v-else-if="error" role="alert">{{ error }}</p>
    <p v-else-if="!items.length">No saved graphs yet.</p>
    <button v-for="item in items" :key="item.id" :data-graph="item.id" @click="open(item.id)">{{ item.name }}</button>
    <button v-for="(_, i) in diagrams" :key="'diagram-' + i" @click="emit('convert', i)">Convert draw.io diagram {{ i + 1 }} from page</button>
    <div class="dms-actions" style="flex-wrap:wrap">
      <button @click="emit('close')">Close</button>
      <button @click="importing = true">Import draw.io</button>
      <button class="primary" :disabled="loading" @click="open()">New graph</button>
    </div>
  </Modal>
</template>
