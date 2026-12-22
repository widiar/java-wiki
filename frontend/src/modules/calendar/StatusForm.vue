<script setup lang="ts">
import { computed, ref } from 'vue'
import Modal from '../../shared/Modal.vue'
import Select from '../../shared/Select.vue'
import { statusLabels, type Entry, type EventStatus, type StatusChange } from './calendar'

const props = defineProps<{ entry: Entry; busy: boolean; error: string }>()
const emit = defineEmits<{ close: []; save: [change: StatusChange] }>()

const current = props.entry.status ?? ''
const status = ref<EventStatus>(current === 'tbd' ? 'resched' : current)
const tbd = ref(current === 'tbd')
const note = ref(props.entry.statusNote ?? '')
const start = ref(props.entry.start)
const end = ref(props.entry.end)
const options = (['', 'done', 'canceled', 'resched'] as const).map(value => ({ value, label: statusLabels[value] }))
const hasNote = computed(() => status.value === 'canceled' || status.value === 'resched')
const moving = computed(() => status.value === 'resched' && !tbd.value)

const invalid = computed(() => {
  if (!moving.value) return ''
  if (!start.value || !end.value) return 'Isi tanggal baru atau pilih TBD.'
  if (end.value < start.value) return 'End date must be on or after start date.'
  if (current !== 'resched' && start.value === props.entry.start && end.value === props.entry.end) {
    return 'Pilih tanggal baru yang berbeda.'
  }
  if (start.value === end.value && props.entry.workDetails?.some(w => w.endTime < w.startTime)) {
    return 'Ada pekerjaan yang melewati tengah malam. End date harus setelah start date.'
  }
  return ''
})

function submit() {
  if (invalid.value) return
  emit('save', {
    status: status.value === 'resched' && tbd.value ? 'tbd' : status.value,
    note: hasNote.value ? note.value.trim() : '',
    start: moving.value ? start.value : props.entry.start,
    end: moving.value ? end.value : props.entry.end,
  })
}
</script>

<template>
  <Modal class="calendar-dialog" title="Ubah status" :busy="busy" @cancel="$emit('close')">
    <form @submit.prevent="submit">
      <p>{{ entry.description }}</p>
      <div class="status-select">
        <span>Status</span>
        <Select label="Status" v-model="status" :options="options" :disabled="busy" />
      </div>
      <template v-if="status === 'resched'">
        <label class="tbd"><input type="checkbox" v-model="tbd" :disabled="busy" />TBD (tanggal belum ditentukan)</label>
        <div v-if="!tbd" class="date-pair">
          <label>Start date baru<input type="date" v-model="start" required :disabled="busy" @change="end < start && (end = start)" /></label>
          <label>End date baru<input type="date" v-model="end" :min="start" required :disabled="busy" /></label>
        </div>
      </template>
      <label v-if="hasNote">Catatan (opsional)<textarea v-model="note" rows="3" maxlength="1000" :disabled="busy"></textarea></label>
      <p v-if="invalid || error" role="alert">{{ invalid || error }}</p>
      <div class="dms-actions">
        <button type="button" :disabled="busy" @click="$emit('close')">Cancel</button>
        <button class="primary" :disabled="busy || !!invalid">Save status</button>
      </div>
    </form>
  </Modal>
</template>

<style scoped>
.status-select { font-size:.9rem; }
.status-select :deep(.dms-select) { margin-top:.5rem; }
.status-select :deep(.dms-select ul) { position:static; margin-top:.25rem; max-height:none; }
.workspace .calendar-dialog .tbd { display:flex; align-items:center; gap:.5rem; }
.tbd input { width:auto; margin:0; }
</style>
