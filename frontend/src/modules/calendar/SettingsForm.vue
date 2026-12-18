<script setup lang="ts">
import { computed, ref } from 'vue'
import HolidayImport from './HolidayImport.vue'
import Modal from '../../shared/Modal.vue'
import type { Settings } from './calendar'
const props = defineProps<{ years: number[]; initial?: Settings; busy: boolean; error: string }>()
const emit = defineEmits<{ imported: [years: number[]]; close: []; save: [settings: Settings] }>()
const importing = ref(false)
const start = ref(props.initial?.start ?? '')
const end = ref(props.initial?.end ?? '')
const anchors = ref(props.initial?.anchors.slice() ?? ['','','',''])
const countHolidays = ref(props.initial?.countHolidays ?? false)
const exclude = ref(props.initial?.exclude.join('\n') ?? '')
const invalid = computed(() => anchors.value.some(date => date && [0,6].includes(new Date(date+'T12:00:00').getDay())))
function save() {
  if (invalid.value || importing.value || props.busy) return
  emit('save',{ start:start.value, end:end.value, anchors:anchors.value, countHolidays:countHolidays.value,
    exclude:exclude.value.split('\n').map(s => s.trim()).filter(Boolean) })
}
</script>
<template>
  <Modal class="calendar-dialog" title="Calendar settings" :busy="busy || importing" @cancel="emit('close')">
    <HolidayImport :years="years" :busy="busy" @pending="importing = $event" @imported="emit('imported', $event)" />
    <form @submit.prevent="save">
      <p>Set the shared schedule for all four groups. Each rotation repeats every four working days.</p>
      <div class="date-pair">
        <label>Period start<input type="date" required autofocus v-model="start" /></label>
        <label>Period end<input type="date" required v-model="end" :min="start" /></label>
      </div>
      <div class="date-pair">
        <label v-for="(_,i) in anchors" :key="i">First WFH · Group {{ 'ABCD'[i] }} ({{ i+1 }})
          <input type="date" required v-model="anchors[i]" :min="start" :max="end" />
        </label>
      </div>
      <label><input type="checkbox" v-model="countHolidays" /> Count weekday holidays toward the rotation</label>
      <label>Ignore holidays by date or exact name, one per line
        <textarea rows="3" v-model="exclude" placeholder="YYYY-MM-DD"></textarea>
      </label>
      <p v-if="invalid || error" role="alert">{{ invalid ? 'Choose a weekday for each group.' : error }}</p>
      <div class="dms-actions">
        <button type="button" :disabled="busy || importing" @click="emit('close')">Cancel</button>
        <button class="primary" :disabled="busy || importing || invalid">Save settings</button>
      </div>
    </form>
  </Modal>
</template>
