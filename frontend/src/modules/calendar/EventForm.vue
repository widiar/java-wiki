<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ArrowDown, ArrowUp, Plus, Trash2 } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import Select from '../../shared/Select.vue'
import WorkDescriptionEditor from './WorkDescriptionEditor.vue'
import { tags, usesWorkDetails, type Entry } from './calendar'

const props = defineProps<{ initial: Entry; busy: boolean; error: string }>()
const emit = defineEmits<{ close: []; save: [entry: Entry] }>()

type WorkRow = { key: number; startTime: string; endTime: string; description: string }
let nextKey = 1
function makeRow(startTime = '', endTime = '', description = ''): WorkRow {
  return { key: nextKey++, startTime, endTime, description }
}

const draft = ref<Entry>({ ...props.initial })
const workRows = ref<WorkRow[]>(
  (props.initial.workDetails ?? []).map(item => makeRow(item.startTime, item.endTime, item.description)),
)

const isWorkType = computed(() => usesWorkDetails(draft.value.tag))
if (isWorkType.value && !workRows.value.length) {
  workRows.value.push(makeRow(draft.value.startTime, draft.value.endTime, ''))
}

watch(() => draft.value.tag, tag => {
  if (usesWorkDetails(tag) && !workRows.value.length) {
    workRows.value.push(makeRow(draft.value.startTime, draft.value.endTime, ''))
  }
})

const options = Object.entries(tags)
  .filter(([key]) => key !== 'wfh' && key !== 'libur')
  .map(([value, label]) => ({ value, label }))

const invalid = computed(() => {
  const d = draft.value
  if (d.end < d.start) return 'End date must be on or after start date.'
  if (isWorkType.value) {
    if (!workRows.value.length) return 'Tambahkan minimal satu detail pekerjaan.'
    for (const row of workRows.value) {
      if (!row.startTime || !row.endTime) return 'Isi perkiraan start dan end untuk semua pekerjaan.'
      if (d.start === d.end && row.endTime < row.startTime) {
        return 'Perkiraan end harus sama atau setelah perkiraan start.'
      }
      if (!row.description.trim()) return 'Isi deskripsi untuk semua pekerjaan.'
    }
    return ''
  }
  if (d.endTime && !d.startTime) return 'Enter a start time.'
  if (d.start === d.end && d.endTime && d.endTime < d.startTime) return 'End time must be on or after start time.'
  return ''
})

function addWork() {
  if (workRows.value.length >= 100) return
  workRows.value.push(makeRow())
}

function removeWork(index: number) {
  if (workRows.value.length <= 1) return
  workRows.value.splice(index, 1)
}

function moveWork(index: number, delta: number) {
  const next = index + delta
  if (next < 0 || next >= workRows.value.length) return
  const [item] = workRows.value.splice(index, 1)
  workRows.value.splice(next, 0, item)
}

function submit() {
  if (invalid.value) return
  if (isWorkType.value) {
    emit('save', {
      ...draft.value,
      startTime: '',
      endTime: '',
      workDetails: workRows.value.map(({ startTime, endTime, description }) => ({
        startTime,
        endTime,
        description: description.trim(),
      })),
    })
    return
  }
  emit('save', { ...draft.value, workDetails: [] })
}
</script>

<template>
  <Modal :class="['calendar-dialog', { 'calendar-dialog-work': isWorkType }]"
    :title="draft.id ? 'Edit event' : 'Add event'" :busy="busy" @cancel="$emit('close')">
    <form @submit.prevent="submit">
      <p>Anyone who can open Calendar, including guests, can see this event.</p>
      <label>Title<input autofocus v-model="draft.description" required /></label>
      <div class="date-pair">
        <label>Start date<input type="date" v-model="draft.start" required @change="draft.end < draft.start && (draft.end = draft.start)" /></label>
        <label>End date<input type="date" v-model="draft.end" :min="draft.start" required /></label>
      </div>
      <div class="event-type">
        <span>Type</span>
        <Select label="Event type" v-model="draft.tag" :options="options" />
      </div>

      <div v-if="isWorkType" class="work-list">
        <div class="work-list-head">
          <strong>Detail pekerjaan ({{ workRows.length }})</strong>
          <button type="button" class="add-work" :disabled="busy || workRows.length >= 100" @click="addWork">
            <Plus :size="15" aria-hidden="true" />Tambah
          </button>
        </div>
        <div v-for="(row, idx) in workRows" :key="row.key" class="work-card">
          <div class="work-card-top">
            <span class="work-index">Pekerjaan #{{ idx + 1 }}</span>
            <div class="work-card-actions">
              <button type="button" aria-label="Pindah pekerjaan ke atas" :disabled="busy || idx === 0" @click="moveWork(idx, -1)">
                <ArrowUp :size="14" aria-hidden="true" />
              </button>
              <button type="button" aria-label="Pindah pekerjaan ke bawah" :disabled="busy || idx === workRows.length - 1" @click="moveWork(idx, 1)">
                <ArrowDown :size="14" aria-hidden="true" />
              </button>
              <button type="button" aria-label="Hapus pekerjaan" :disabled="busy || workRows.length <= 1" @click="removeWork(idx)">
                <Trash2 :size="14" aria-hidden="true" />
              </button>
            </div>
          </div>
          <div class="date-pair">
            <label>Perkiraan start<input type="time" v-model="row.startTime" required :disabled="busy" /></label>
            <label>Perkiraan end<input type="time" v-model="row.endTime" required :disabled="busy" /></label>
          </div>
          <div class="work-desc-field">
            <span>Deskripsi</span>
            <WorkDescriptionEditor v-model="row.description" :disabled="busy" />
          </div>
        </div>
      </div>

      <div v-else class="date-pair">
        <label>Start time<input type="time" v-model="draft.startTime" /></label>
        <label>End time<input type="time" v-model="draft.endTime" /></label>
      </div>

      <p v-if="invalid || error" role="alert">{{ invalid || error }}</p>
      <div class="dms-actions">
        <button type="button" :disabled="busy" @click="$emit('close')">Cancel</button>
        <button class="primary" :disabled="busy || !!invalid || !draft.description.trim()">Save event</button>
      </div>
    </form>
  </Modal>
</template>

<style scoped>
.calendar-dialog-work { width: min(44rem, 94vw); }
.event-type { font-size:.9rem; }
.event-type :deep(.dms-select) { margin-top:.5rem; }
.event-type :deep(.dms-select ul) { position:static; margin-top:.25rem; max-height:none; }
.work-list { display: grid; gap: .6rem; margin-top: .25rem; }
.work-list-head { display: flex; align-items: center; justify-content: space-between; gap: .5rem; font-size: .9rem; }
.workspace .add-work { border: 1px dashed var(--line); padding: .32rem .65rem; font-size: .83rem; }
.work-card {
  display: grid; gap: .5rem; padding: .7rem .8rem;
  border: 1px solid var(--line); border-radius: .6rem; background: var(--panel);
}
.work-card-top { display: flex; align-items: center; justify-content: space-between; gap: .5rem; }
.work-index {
  font-size: .78rem; font-weight: 700; padding: .15rem .5rem; border-radius: 1rem;
  background: var(--tint); color: var(--accent);
}
.work-card-actions { display: flex; gap: .2rem; }
.workspace .work-card-actions button { padding: .28rem; }
.work-desc-field span { display: block; font-size: .9rem; }
</style>
