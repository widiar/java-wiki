<script setup lang="ts">
import { computed, ref, shallowRef } from 'vue'
import { api } from '../wiki/api'

type HolidayFile = { version: number; startYear: number; endYear: number; holidays: { date: string; name: string }[] }
const props = defineProps<{ years: number[]; busy: boolean }>()
const emit = defineEmits<{ imported: [years: number[]]; pending: [value: boolean] }>()
const data = shallowRef<HolidayFile>()
const error = ref('')
const pending = ref(false)
const changed = computed(() => props.years.filter(y => data.value && y >= data.value.startYear && y <= data.value.endYear))
function wait(value: boolean) {
  pending.value = value
  emit('pending', value)
}
async function choose(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  data.value = undefined
  error.value = ''
  wait(true)
  try {
    const parsed: HolidayFile = JSON.parse(await file.text())
    const { version, startYear, endYear, holidays } = parsed
    if (version !== 1 || !Number.isInteger(startYear) || !Number.isInteger(endYear) ||
      startYear < 1000 || endYear > 9998 || startYear > endYear || !Array.isArray(holidays)) throw new Error()
    const years = new Set<number>()
    const keys = new Set<string>()
    for (const { date, name } of holidays) {
      const year = Number(date.slice(0, 4))
      if (!/^\d{4}-\d\d-\d\d$/.test(date) || new Date(date).toISOString().slice(0, 10) !== date ||
        year < startYear || year > endYear || !name.trim()) throw new Error()
      years.add(year)
      keys.add(date + ':' + name)
    }
    if (years.size !== endYear - startYear + 1 || keys.size !== holidays.length) throw new Error()
    data.value = parsed
  } catch {
    error.value = 'Choose a valid holiday JSON file with entries for every year and no duplicates.'
  } finally { wait(false) }
}
async function confirm() {
  if (!data.value || pending.value || props.busy) return
  wait(true)
  error.value = ''
  try {
    await api('calendar/holidays', 'POST', data.value)
    emit('imported', [...new Set(data.value.holidays.map(h => Number(h.date.slice(0, 4))))])
    data.value = undefined
  } catch {
    error.value = 'Import failed. Check the file and your connection, then retry.'
  } finally { wait(false) }
}
</script>
<template>
  <section class="holiday-import">
    <strong>Indonesian holidays</strong>
    <small>Imported years: {{ years.join(', ') || 'None' }}</small>
    <label>Import holidays (.json)
      <input type="file" accept=".json,application/json" :disabled="busy || pending" @change="choose" />
    </label>
    <template v-if="data">
      <p>{{ data.startYear }}–{{ data.endYear }} · {{ data.holidays.length }} entries</p>
      <p v-if="changed.length">Replace holidays for {{ changed.join(', ') }}.</p>
      <small>Import applies immediately. Other years, manual events and schedule settings stay unchanged.</small>
      <div class="dms-actions">
        <button type="button" :disabled="pending" @click="data = undefined; error = ''">Discard file</button>
        <button type="button" class="primary" :disabled="pending || busy" @click="confirm">Confirm import</button>
      </div>
    </template>
    <p v-if="error" role="alert">{{ error }}</p>
  </section>
</template>
<style scoped>
.holiday-import { display: grid; gap: .4rem; padding: .8rem; background: var(--panel); border: 1px solid var(--line); border-radius: .6rem; }
.holiday-import p, .holiday-import .dms-actions { margin: 0; }
.holiday-import input { max-width: 100%; }
</style>
