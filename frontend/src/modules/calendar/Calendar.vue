<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ChevronLeft, ChevronRight, Plus, Settings2, Pencil, Trash2 } from '@lucide/vue'
import { api, message } from '../wiki/api'
import Modal from '../../shared/Modal.vue'
import Toast from '../../shared/Toast.vue'
import MonthGrid from './MonthGrid.vue'
import SettingsForm from './SettingsForm.vue'
import EventForm from './EventForm.vue'
import { dateKey, tags, type Entry, type Settings } from './calendar'

const props = defineProps<{ editable?: boolean }>()
const holidayStatus = ref('')
const month = ref(new Date())
const title = computed(() => month.value.toLocaleDateString('en-US',{month:'long',year:'numeric'}))
const selected = ref('')
const entries = ref<Entry[]>([])
const details = computed(() => entries.value.filter(e => e.start <= selected.value && e.end >= selected.value))
const googleEnabled = ref(false)
const settings = ref<Settings>()
const configuring = ref(false)
function configure(value: Settings) {
  run(async () => {
    await api('calendar/config','POST',value)
    configuring.value = false
    const current = dateKey(month.value).slice(0,7)
    if (current < value.start.slice(0,7) || current > value.end.slice(0,7)) month.value = new Date(value.start+'T12:00:00')
  }, 'Calendar settings saved.')
}
const editing = ref<Entry>()
const deleting = ref<Entry>()
const busy = ref(false)
const error = ref('')
const notice = ref('')
function changeMonth(delta: number) {
  month.value = new Date(month.value.getFullYear(),month.value.getMonth()+delta,1)
}
function add(day = dateKey(new Date())) {
  error.value = ''
  selected.value = ''
  editing.value = { id:null, description:'', start:day, end:day, startTime:'', endTime:'', tag:'event' }
}
async function load() {
  const [view, config] = await Promise.all([
    api<{ entries: Entry[]; holidayStatus: string }>('public/calendar'),
    props.editable ? api<{settings: Settings | null; googleEnabled: boolean}>('calendar/config') : null,
  ])
  settings.value = config?.settings ?? undefined
  googleEnabled.value = config?.googleEnabled ?? false
  entries.value = view.entries
  holidayStatus.value = view.holidayStatus
}
async function run(action: () => Promise<unknown>, success = '') {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    await action()
    editing.value = deleting.value = undefined
    notice.value = success
    await load()
  } catch (e) { error.value = message(e) }
  finally { busy.value = false }
}
function save(event: Entry) {
  run(async () => {
    await api(event.id ? 'calendar/event/'+event.id : 'calendar/event', event.id ? 'PUT' : 'POST', event)
    month.value = new Date(event.start+'T12:00:00')
  },'Event saved.')
}
onMounted(() => run(async () => {}))
</script>
<template>
  <section class="calendar">
    <div class="calendar-bar">
      <div v-if="editable" class="cal-buttons">
        <button class="primary" @click="add()" :disabled="busy"><Plus :size="16"/>Add event</button>
        <button aria-label="Calendar settings" title="Calendar settings" :disabled="busy" @click="configuring=true; error=''"><Settings2 :size="18"/></button>
      </div>
      <h1 aria-live="polite">{{ title }}</h1>
      <div class="cal-buttons">
        <button aria-label="Previous month" @click="changeMonth(-1)"><ChevronLeft :size="18"/></button>
        <button @click="month=new Date()">Today</button>
        <button aria-label="Next month" @click="changeMonth(1)"><ChevronRight :size="18"/></button>
      </div>
    </div>
    <div class="cal-legend"><span v-for="(name,key) in tags" :key="key" :data-tag="key">{{ name }}</span></div>
    <SettingsForm v-if="configuring" :initial="settings" :busy="busy" :error="error" @close="configuring=false; error=''" @save="configure"/>
    <button v-if="editable && !settings && !busy && !error" class="setup" @click="configuring=true">Set up WFH rotation and freeze dates</button>
    <p v-if="busy" role="status">Updating calendar…</p>
    <p v-if="error && !editing && !deleting && !configuring" role="alert">{{ error }}</p>
    <p v-if="editable && !googleEnabled && !busy && !error" role="status">Set GOOGLE_API_KEY on the server to load Indonesian holidays and WFH dates.</p>
    <p v-else-if="holidayStatus === 'unavailable'" role="status">Holidays and WFH dates are unavailable. Try again later.</p>
    <p v-else-if="holidayStatus === 'stale'" role="status">Google Calendar could not refresh. Holidays and WFH dates use the last available data.</p>
    <MonthGrid :entries="entries" :month="month" @select="selected=$event" />
    <Toast :text="notice" @clear="notice=''" />
    <Modal v-if="selected" class="calendar-dialog" :title="new Date(selected+'T12:00:00').toLocaleDateString('en-US',{dateStyle:'full'})" @cancel="selected=''">
      <p v-if="!details.length">No events scheduled.</p>
      <div v-for="(e,i) in details" :key="i" class="cal-item" :data-tag="e.tag">
        <div><small>{{ tags[e.tag] }}</small><strong>{{ e.description }}</strong>
          <small>{{ e.start }} {{ e.startTime }} {{ e.end !== e.start ? ' – '+e.end : '' }} {{ e.endTime ? ' – '+e.endTime : '' }}</small>
        </div>
        <template v-if="editable && e.id">
          <button title="Edit event" aria-label="Edit event" @click="selected=''; editing=e; error=''"><Pencil :size="16"/></button>
          <button title="Delete event" aria-label="Delete event" @click="selected=''; deleting=e; error=''"><Trash2 :size="16"/></button>
        </template>
      </div>
      <div class="dms-actions">
        <button @click="selected=''">Close</button>
        <button v-if="editable" class="primary" @click="add(selected)">Add event</button>
      </div>
    </Modal>
    <EventForm v-if="editing" :initial="editing" :busy="busy" :error="error" @close="editing=undefined; error=''" @save="save"/>
    <Modal v-if="deleting" title="Delete event?" :busy="busy" @cancel="deleting=undefined; error=''">
      <p>{{ deleting.description }}</p>
      <p v-if="error" role="alert">{{ error }}</p>
      <div class="dms-actions">
        <button :disabled="busy" @click="deleting=undefined; error=''">Cancel</button>
        <button class="primary" :disabled="busy" @click="run(() => api('calendar/event/'+deleting?.id,'DELETE'),'Event deleted.')">Delete</button>
      </div>
    </Modal>
  </section>
</template>
<style>
.calendar { container-type:inline-size; }
.calendar [data-tag] { --tone:var(--accent); }
.calendar [data-tag=libur] { --tone:light-dark(#b22c4e,#ff9eb1); }
.calendar [data-tag=imple] { --tone:light-dark(#3055c6,#9abaff); }
.calendar [data-tag=freeze] { --tone:var(--muted); }
.calendar [data-tag=wfh] { --tone:light-dark(#06755e,#84dec7); }
.calendar [data-tag=major] { --tone:light-dark(#a34d0c,#ffbc80); }
.calendar [data-tag=event] { --tone:light-dark(#7042ad,#d5afff); }
.calendar-bar,.cal-buttons,.cal-legend,.cal-item { display:flex; align-items:center; gap:.4rem; }
.calendar-bar { justify-content:space-between; flex-wrap:wrap; }
.calendar-bar h1 { margin:0; font-size:1.5rem; }
.cal-legend { margin:1rem 0; gap:1rem; flex-wrap:wrap; font-size:.8rem; color:var(--muted); }
.cal-legend span::before { content:''; display:inline-block; width:.55rem; height:.55rem; background:var(--tone); margin-right:.4rem; border-radius:50%; }
.cal-item { padding:.7rem; border-left:3px solid var(--tone); background:var(--panel); margin-block:.65rem; border-radius:.25rem; }
.cal-item div { flex:1; min-width:0; }
.cal-item small { display:block; color:var(--tone); }
.cal-item strong { display:block; margin:.2rem 0; }
.workspace .calendar-dialog { overflow:auto; max-height:90dvh; }
.workspace .calendar-dialog form { display:grid; gap:.5rem; }
.calendar-dialog textarea { display:block; width:100%; margin-top:.5rem; }
.workspace .calendar .setup { color:var(--accent); background:var(--tint); margin-bottom:1rem; }
.calendar-dialog label { display:block; font-size:.9rem; min-width:0; }
.calendar-dialog .date-pair { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:.75rem; }
.calendar-dialog .dms-select ul { max-height:10rem; }
@container (max-width: 40rem) {
  .calendar-bar h1 { order:-1; width:100%; margin-bottom:.6rem; }
  .cal-buttons { gap:0; }
}
</style>
