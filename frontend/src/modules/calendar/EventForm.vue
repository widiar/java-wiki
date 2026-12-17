<script setup lang="ts">
import { computed, ref } from 'vue'
import Modal from '../../shared/Modal.vue'
import Select from '../../shared/Select.vue'
import { tags, type Entry } from './calendar'
const props = defineProps<{ initial: Entry; busy: boolean; error: string }>()
defineEmits<{ close: []; save: [entry: Entry] }>()
const draft = ref({ ...props.initial })
const options = Object.entries(tags).filter(([key]) => key !== 'wfh' && key !== 'libur').map(([value,label]) => ({ value, label }))
const invalid = computed(() => {
  const d = draft.value
  if (d.end < d.start) return 'End date must be on or after start date.'
  if (d.endTime && !d.startTime) return 'Enter a start time.'
  if (d.start === d.end && d.endTime && d.endTime < d.startTime) return 'End time must be on or after start time.'
  return ''
})
</script>
<template>
  <Modal class="calendar-dialog" :title="draft.id ? 'Edit event' : 'Add event'" :busy="busy" @cancel="$emit('close')">
    <form @submit.prevent="!invalid && $emit('save', draft)">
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
      <div class="date-pair">
        <label>Start time<input type="time" v-model="draft.startTime" :required="draft.tag === 'imple'" /></label>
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
.event-type { font-size:.9rem; }
.event-type :deep(.dms-select) { margin-top:.5rem; }
.event-type :deep(.dms-select ul) { position:static; margin-top:.25rem; max-height:none; }
</style>
