<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ArrowLeft, ArrowRight, Clock, Plus, Users, Settings2, Pencil, Trash2, CircleCheck, Eye, EyeOff, Shield } from '@lucide/vue'
import { api, message } from '../wiki/api'
import Modal from '../../shared/Modal.vue'
import Toast from '../../shared/Toast.vue'
import MonthGrid from './MonthGrid.vue'
import SettingsForm from './SettingsForm.vue'
import GroupForm from './GroupForm.vue'
import EventForm from './EventForm.vue'
import StatusForm from './StatusForm.vue'
import EventStatusBadge from './EventStatusBadge.vue'
import PiketManageModal from './PiketManageModal.vue'
import WorkDescriptionView from './WorkDescriptionView.vue'
import { dateKey, tags, filterTags, usesWorkDetails, type Entry, type StatusChange, type FilterTag, type Settings, type Groups, type GroupKey, type PiketEntry, type PicNames } from './calendar'

const props = defineProps<{ editable?: boolean; username?: string }>()
const holidayStatus = ref('')
const month = ref(new Date())
const title = computed(() => month.value.toLocaleDateString('en-US',{month:'long',year:'numeric'}))
const selected = ref('')
const entries = ref<Entry[]>([])
type Tag = FilterTag
const storageKey = 'dms-calendar-hidden:' + (props.username ? 'member:' + props.username : 'guest')
/** Tags hidden by this viewer, remembered per user (or guest) in localStorage. */
function readHidden(): Tag[] {
  try {
    const stored = JSON.parse(localStorage.getItem(storageKey) ?? '[]')
    return (Object.keys(filterTags) as Tag[]).filter(tag => Array.isArray(stored) && stored.includes(tag))
  } catch { return [] }
}
const hidden = ref(readHidden())
function setHidden(next: Tag[]) {
  hidden.value = next
  try { localStorage.setItem(storageKey, JSON.stringify(next)) }
  catch { notice.value = 'Visibility changes apply only until this page reloads.' }
}
function toggleTag(tag: Tag) {
  setHidden(hidden.value.includes(tag) ? hidden.value.filter(t => t !== tag) : [...hidden.value, tag])
}
const visible = computed(() => entries.value.filter(e => !hidden.value.includes(e.tag)))
const dayEntries = computed(() => visible.value.filter(e => e.start <= selected.value && e.end >= selected.value))
const details = computed(() => dayEntries.value.filter(e => e.tag !== 'wfh'))
/** Opens the day panel; a day with only WFH entries has nothing to list, so it stays closed. */
function openDay(date: string) {
  selected.value = date
  if (dayEntries.value.length && !details.value.length) selected.value = ''
}
const holidayYears = ref<number[]>([])
const settings = ref<Settings>()
const groups = ref<Groups>({a:[],b:[],c:[],d:[]})
const piket = ref<PiketEntry[]>([])
const picNames = ref<PicNames>({})
const activeGroup = ref<GroupKey>()
const activePiket = ref<{ date: string; entry: PiketEntry }>()
const managingPiket = ref(false)
const managing = ref(false)
function openPiket(date: string, entry: PiketEntry) {
  selected.value = ''
  activePiket.value = { date, entry }
}
function piketSaved(text: string) {
  managingPiket.value = false
  run(async () => {}, text)
}
const activePiketPics = computed(() => {
  if (!activePiket.value) return []
  const e = activePiket.value.entry
  return [
    { role: 'PIC 1', initial: e.pic1 },
    { role: 'PIC 2', initial: e.pic2 },
    { role: 'PIC 3', initial: e.pic3 },
  ].map(item => ({
    ...item,
    fullName: item.initial ? picNames.value[item.initial] : '',
  }))
})
function saveGroups(value: Groups) {
  run(async () => {
    await api('calendar/groups','POST',value)
    managing.value = false
  }, 'WFH groups saved.')
}
const configuring = ref(false)
function imported(years: number[]) {
  holidayYears.value = [...new Set([...holidayYears.value, ...years])].sort()
  run(async () => {}, 'Holidays imported.')
}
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
const changingStatus = ref<Entry>()
const viewingWork = ref<Entry>()
const workReturnDate = ref('')
function openWorkDetail(entry: Entry) {
  workReturnDate.value = selected.value
  selected.value = ''
  viewingWork.value = entry
}
function backToDay() {
  const date = workReturnDate.value
  viewingWork.value = undefined
  workReturnDate.value = ''
  if (date) selected.value = date
}
function closeWorkDetail() {
  viewingWork.value = undefined
  workReturnDate.value = ''
}
const busy = ref(false)
const error = ref('')
const notice = ref('')
function changeMonth(delta: number) {
  month.value = new Date(month.value.getFullYear(),month.value.getMonth()+delta,1)
}
function add(day = dateKey(new Date()), end = day) {
  error.value = ''
  selected.value = ''
  editing.value = { id:null, description:'', start:day, end, startTime:'', endTime:'', tag:'event', workDetails:[] }
}
async function load() {
  const [view, config] = await Promise.all([
    api<{ entries: Entry[]; groups: Groups; holidayStatus: string; piket?: PiketEntry[]; picNames?: PicNames }>('public/calendar'),
    props.editable ? api<{settings: Settings | null; holidayYears: number[]}>('calendar/config') : null,
  ])
  settings.value = config?.settings ?? undefined
  holidayYears.value = config?.holidayYears ?? []
  groups.value = view.groups ?? {a:[],b:[],c:[],d:[]}
  piket.value = view.piket ?? []
  picNames.value = view.picNames ?? {}
  entries.value = view.entries
  holidayStatus.value = view.holidayStatus
}
/** Runs one change at a time, shows `success` and reloads the calendar. */
async function run(action: () => Promise<unknown>, success = '') {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    await action()
    editing.value = deleting.value = changingStatus.value = undefined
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
function saveStatus(change: StatusChange) {
  run(async () => {
    await api('calendar/event/'+changingStatus.value?.id+'/status','PUT',change)
    if (change.status === 'resched') month.value = new Date(change.start+'T12:00:00')
  },'Status saved.')
}
onMounted(() => run(async () => {}))
</script>
<template>
  <section class="calendar">
    <div class="calendar-bar">
      <div v-if="editable" class="cal-buttons">
        <button class="primary" @click="add()" :disabled="busy"><Plus :size="16"/>Add event</button>
        <button aria-label="Piket schedule" title="Piket & PIC" :disabled="busy" @click="managingPiket=true; error=''"><Shield :size="18"/></button>
        <button aria-label="WFH groups" title="WFH groups" :disabled="busy" @click="managing=true; error=''"><Users :size="18"/></button>
        <button aria-label="Calendar settings" title="Calendar settings" :disabled="busy" @click="configuring=true; error=''"><Settings2 :size="18"/></button>
      </div>
      <h1 aria-live="polite">{{ title }}</h1>
      <div class="cal-buttons">
        <button aria-label="Previous month" @click="changeMonth(-1)"><ArrowLeft :size="18"/></button>
        <button @click="month=new Date()">Today</button>
        <button aria-label="Next month" @click="changeMonth(1)"><ArrowRight :size="18"/></button>
      </div>
    </div>

    <div class="event-filters" role="group" aria-label="Event visibility">
      <button v-for="(label,tag) in filterTags" :key="tag" type="button" :data-tag="tag"
        :aria-pressed="!hidden.includes(tag)" :title="(hidden.includes(tag) ? 'Show ' : 'Hide ') + label"
        @click="toggleTag(tag)">
        <EyeOff v-if="hidden.includes(tag)" :size="15" aria-hidden="true" />
        <Eye v-else :size="15" aria-hidden="true" />
        {{ label }}
      </button>
      <button v-if="hidden.length" type="button" @click="setHidden([])">Show all</button>
    </div>
    <SettingsForm v-if="configuring" :years="holidayYears" @imported="imported" :initial="settings" :busy="busy" :error="error" @close="configuring=false; error=''" @save="configure"/>
    <PiketManageModal v-if="managingPiket" :piket="piket" :pic-names="picNames" :busy="busy" @close="managingPiket=false; error=''" @saved="piketSaved" />
    <p v-if="busy" role="status">Updating calendar…</p>
    <p v-if="error && !editing && !deleting && !changingStatus && !configuring && !managing && !managingPiket" role="alert">{{ error }}</p>
    <p v-if="holidayStatus === 'unavailable'" role="status">Holidays and WFH dates are unavailable. {{ editable ? 'Import holidays for every year in the schedule using Calendar settings.' : 'Holiday data is incomplete.' }}</p>
    <GroupForm v-if="managing" :initial="groups" :busy="busy" :error="error" @close="managing=false; error=''" @save="saveGroups"/>
    <Modal v-if="activePiket" class="calendar-dialog piket-detail-dialog" :icon="Shield"
      :title="'Piket · ' + new Date(activePiket.date+'T12:00:00').toLocaleDateString('en-US',{dateStyle:'full'})"
      @cancel="activePiket=undefined">
      <p class="piket-period">
        <template v-if="activePiket.entry.weekNo">Minggu {{ activePiket.entry.weekNo }} · </template>
        {{ activePiket.entry.start }} – {{ activePiket.entry.end }}
      </p>
      <div class="piket-pic-list">
        <div v-for="pic in activePiketPics" :key="pic.role" class="piket-pic-card">
          <small>{{ pic.role }}</small>
          <div v-if="pic.initial" class="piket-pic-value">
            <span class="piket-initial">{{ pic.initial }}</span>
            <strong v-if="pic.fullName">{{ pic.fullName }}</strong>
            <span v-else class="piket-unmapped">Nama belum diatur</span>
          </div>
          <span v-else class="piket-unmapped">—</span>
        </div>
      </div>
      <div class="dms-actions"><button @click="activePiket=undefined">Close</button></div>
    </Modal>
    <Modal v-if="activeGroup" class="calendar-dialog" :title="'WFH · Group '+activeGroup.toUpperCase()" @cancel="activeGroup=undefined">
      <ul v-if="groups[activeGroup].length"><li v-for="name in groups[activeGroup]" :key="name">{{ name }}</li></ul>
      <p v-else>No members assigned.</p>
      <div class="dms-actions"><button @click="activeGroup=undefined">Close</button></div>
    </Modal>
    <MonthGrid @group="activeGroup=$event" @piket="openPiket" @turn="changeMonth" :editable="editable && !busy" @range="add"
      :entries="visible" :piket="piket" :show-piket="!hidden.includes('piket')" :month="month" @select="openDay" />
    <Toast :text="notice" @clear="notice=''" />
    <Modal v-if="selected" :class="['calendar-dialog', { 'calendar-dialog-xl': details.length > 4 }]"
      :title="new Date(selected+'T12:00:00').toLocaleDateString('en-US',{dateStyle:'full'})" @cancel="selected=''">
      <p v-if="!details.length">No events scheduled.</p>
      <div v-for="(e,i) in details" :key="i" class="cal-item" :data-tag="e.tag">
        <div class="cal-item-main"><small>{{ tags[e.tag] }}</small><strong>{{ e.description }}</strong>
          <small class="event-when">
            <span>{{ e.start }}{{ e.end !== e.start ? ' – '+e.end : '' }}</span>
            <span v-if="!e.workDetails?.length && e.startTime" class="event-time">
              <span aria-hidden="true">|</span>
              <Clock :size="14" aria-hidden="true" />{{ e.startTime }}{{ e.endTime ? ' – '+e.endTime : '' }}
            </span>
          </small>
          <EventStatusBadge :entry="e" />
          <template v-if="e.workDetails?.length">
            <ul v-if="e.workDetails.length <= 2" class="work-preview-list">
              <li v-for="(item, idx) in e.workDetails" :key="idx" class="work-preview-item">
                <span class="work-item-time">
                  <Clock :size="13" aria-hidden="true" />{{ item.startTime }} – {{ item.endTime }}
                </span>
                <WorkDescriptionView :text="item.description" />
              </li>
            </ul>
            <button v-else type="button" class="work-detail-btn" @click="openWorkDetail(e)">Lihat detail</button>
          </template>
        </div>
        <template v-if="editable && e.id">
          <button v-if="usesWorkDetails(e.tag)" title="Ubah status" aria-label="Ubah status" @click="selected=''; changingStatus=e; error=''"><CircleCheck :size="16"/></button>
          <button title="Edit event" aria-label="Edit event" @click="selected=''; editing=e; error=''"><Pencil :size="16"/></button>
          <button title="Delete event" aria-label="Delete event" @click="selected=''; deleting=e; error=''"><Trash2 :size="16"/></button>
        </template>
      </div>
      <div class="dms-actions">
        <button @click="selected=''">Close</button>
        <button v-if="editable" class="primary" @click="add(selected)">Add event</button>
      </div>
    </Modal>
    <Modal v-if="viewingWork" class="calendar-dialog calendar-dialog-xl work-detail-dialog"
      :title="viewingWork.description" @cancel="closeWorkDetail">
      <div class="work-modal-meta" :data-tag="viewingWork.tag">
        <small>{{ tags[viewingWork.tag] }}</small>
        <span class="event-when">{{ viewingWork.start }}{{ viewingWork.end !== viewingWork.start ? ' – '+viewingWork.end : '' }}</span>
      </div>
      <EventStatusBadge :entry="viewingWork" />
      <ol class="work-detail-list">
        <li v-for="(item, idx) in viewingWork.workDetails" :key="idx" class="work-detail-card">
          <div class="work-detail-head">
            <span class="work-detail-num">#{{ idx + 1 }}</span>
            <span class="work-item-time">
              <Clock :size="14" aria-hidden="true" />{{ item.startTime }} – {{ item.endTime }}
            </span>
          </div>
          <WorkDescriptionView :text="item.description" />
        </li>
      </ol>
      <div class="dms-actions">
        <button v-if="workReturnDate" type="button" @click="backToDay">Kembali</button>
        <button type="button" class="primary" @click="closeWorkDetail">Close</button>
      </div>
    </Modal>
    <EventForm v-if="editing" :initial="editing" :busy="busy" :error="error" @close="editing=undefined; error=''" @save="save"/>
    <StatusForm v-if="changingStatus" :entry="changingStatus" :busy="busy" :error="error" @close="changingStatus=undefined; error=''" @save="saveStatus"/>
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
.workspace main:has(> .calendar) { width:98%; padding-block:1.25rem; }
.calendar { --calendar-panel:#f3f6fa; --day-border:#dce3eb; --weekend:#fff1f2; --day-focus:#9baec8; }
.workspace[data-theme=dark] .calendar { --calendar-panel:#111b2d; --day-border:#304259; --weekend:#372431; --day-focus:#908cff; }
.calendar {
  container-type:inline-size; max-width:80rem; margin:auto; box-sizing:border-box;
  background:var(--calendar-panel); padding:clamp(6px,2.5vw,24px);
  border:1px solid var(--line); border-radius:1rem; box-shadow:0 1px 3px #00000008;
}
.calendar [data-tag] { --tone:var(--accent); }
.calendar [data-tag=libur] { --tone:#b22c4e; }
.workspace[data-theme=dark] .calendar [data-tag=libur] { --tone:#ff9eb1; }
.calendar [data-tag=imple] { --tone:#3055c6; }
.workspace[data-theme=dark] .calendar [data-tag=imple] { --tone:#9abaff; }
.calendar [data-tag=freeze] { --tone:var(--muted); }
.calendar [data-tag=wfh] { --tone:#06755e; }
.workspace[data-theme=dark] .calendar [data-tag=wfh] { --tone:#84dec7; }
.calendar [data-tag=major] { --tone:#a34d0c; }
.workspace[data-theme=dark] .calendar [data-tag=major] { --tone:#ffbc80; }
.calendar [data-tag=support] { --tone:#08756b; }
.workspace[data-theme=dark] .calendar [data-tag=support] { --tone:#70e3cb; }
.calendar [data-tag=event] { --tone:#7042ad; }
.workspace[data-theme=dark] .calendar [data-tag=event] { --tone:#d5afff; }
.calendar [data-tag=piket] { --tone:#4f46e5; }
.workspace[data-theme=dark] .calendar [data-tag=piket] { --tone:#a5b4fc; }
.piket-period { margin:0 0 .85rem; color:var(--muted); font-size:.9rem; font-variant-numeric:tabular-nums; }
.piket-pic-list { display:grid; gap:.55rem; }
.piket-pic-card { padding:.65rem .8rem; background:var(--panel); border:1px solid var(--line); border-radius:.55rem; }
.piket-pic-card small { display:block; color:var(--muted); font-size:.75rem; font-weight:700; text-transform:uppercase; margin-bottom:.25rem; }
.piket-pic-value { display:flex; align-items:center; gap:.55rem; flex-wrap:wrap; }
.piket-initial {
  font-family:ui-monospace,SFMono-Regular,Menlo,monospace; font-size:.82rem; font-weight:700;
  padding:.15rem .45rem; border-radius:.35rem; background:var(--tint); color:var(--accent);
}
.piket-unmapped { color:var(--muted); font-size:.88rem; }
.event-filters { display:flex; flex-wrap:wrap; gap:.4rem; margin-bottom:1rem; }
.workspace .event-filters button {
  gap:.35rem; padding:.38rem .65rem; font-size:.8rem; border-radius:1rem;
  border:1px solid var(--line); background:var(--paper); color:var(--tone,var(--accent));
}
.workspace .event-filters button[aria-pressed=false] {
  color:var(--muted); background:transparent; border-style:dashed; text-decoration:line-through;
}
.workspace .event-filters button:hover { background:var(--tint); border-color:currentColor; }
.cal-buttons,.cal-item { display:flex; align-items:center; gap:.4rem; }
.calendar-bar { display:grid; grid-template-columns:1fr auto 1fr; align-items:center; gap:.5rem; margin-bottom:1rem; }
.calendar-bar h1 { grid-column:2; margin:0; font-size:clamp(1rem,2.5cqw,1.35rem); font-weight:600; }
.calendar-bar .cal-buttons:last-child {
  justify-self:end; background:var(--paper); border:1px solid var(--line); border-radius:.75rem;
  padding:.22rem; box-shadow:0 1px 3px #00000008;
}
.workspace .calendar-bar button { font-size:.875rem; padding:.55rem .7rem; white-space:nowrap; }
.workspace .calendar-bar button.primary { background:#5036ef; color:white; border-radius:.7rem; padding-inline:1rem; }
.workspace .calendar-bar button.primary:hover { background:#4126d2; }
.cal-item { padding:.7rem; border-left:3px solid var(--tone); background:var(--panel); margin-block:.65rem; border-radius:.25rem; }
.cal-item .cal-item-main { flex:1; min-width:0; }
.cal-item small { display:block; color:var(--tone); }
.cal-item .event-when, .event-time { display:flex; align-items:center; gap:.4rem; }
.cal-item .event-when { flex-wrap:wrap; color:var(--muted); font-variant-numeric:tabular-nums; }
.event-time { white-space:nowrap; }
.cal-item strong { display:block; margin:.2rem 0; }
.work-preview-list { list-style:none; margin:.5rem 0 0; padding:0; display:grid; gap:.4rem; }
.work-preview-item {
  padding:.45rem .6rem; border-radius:.35rem; background:var(--paper); border:1px solid var(--line);
  display:grid; gap:.2rem;
}
.work-item-time {
  display:inline-flex; align-items:center; gap:.3rem; font-size:.8rem; font-weight:600;
  color:var(--muted); font-variant-numeric:tabular-nums; white-space:nowrap;
}
.workspace .work-detail-btn {
  margin-top:.45rem; padding:.3rem .65rem; font-size:.82rem; font-weight:600;
  border:1px solid var(--line); background:var(--paper); color:var(--accent); border-radius:.4rem;
}
.workspace .work-detail-btn:hover { background:var(--tint); border-color:var(--accent); }
.work-modal-meta { display:flex; align-items:center; gap:.6rem; flex-wrap:wrap; margin:-.35rem 0 .85rem; }
.work-modal-meta small { color:var(--tone); font-weight:700; }
.work-modal-meta .event-when { color:var(--muted); font-size:.88rem; font-variant-numeric:tabular-nums; }
.work-detail-list { list-style:none; margin:0; padding:0; display:grid; gap:.6rem; }
.work-detail-card {
  padding:.75rem .85rem; border-radius:.55rem; background:var(--panel); border:1px solid var(--line);
  display:grid; gap:.35rem;
}
.work-detail-head { display:flex; align-items:center; gap:.55rem; }
.work-detail-num {
  font-size:.76rem; font-weight:700; padding:.12rem .48rem; border-radius:1rem;
  background:var(--tint); color:var(--accent);
}
.workspace .calendar-dialog { overflow:auto; max-height:90dvh; }
.workspace .calendar-dialog-xl { width:min(56rem, 94vw); }
.workspace .calendar-dialog form { display:grid; gap:.5rem; }
.calendar-dialog textarea { display:block; width:100%; margin-top:.5rem; }
.calendar-dialog label { display:block; font-size:.9rem; min-width:0; }
.calendar-dialog .date-pair { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:.75rem; }
.calendar-dialog .dms-select ul { max-height:10rem; }
@container (max-width: 36rem) {
  .calendar-bar { grid-template-columns:1fr auto; }
  .calendar-bar h1 { grid-column:1/-1; grid-row:1; text-align:center; }
  .cal-buttons { gap:0; }
  .calendar-bar .cal-buttons:last-child { grid-column:2; }
  .workspace .calendar-bar button, .workspace .calendar-bar button.primary { padding:.5rem; font-size:.75rem; }
}
</style>
