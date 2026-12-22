<script setup lang="ts">
import { computed, ref, onBeforeUnmount } from 'vue'
import { Shield } from '@lucide/vue'
import { dateKey, calendarDays, piketForDate, statusLabels, type GroupKey, type Entry, type PiketEntry } from './calendar'
const props = withDefaults(defineProps<{ editable?: boolean; month: Date; entries: Entry[]; piket?: PiketEntry[]; showPiket?: boolean }>(), {
  piket: () => [],
  showPiket: true,
})
const emit = defineEmits<{ group: [key: GroupKey]; piket: [date: string, entry: PiketEntry]; turn: [delta: number]; select: [date: string]; range: [start: string, end: string] }>()
const drag = ref<{ pointer: number; from: string; to: string }>()
const range = computed(() => drag.value ? [drag.value.from,drag.value.to].sort() : [])
const grid = ref<HTMLElement>()
const preview = ref('')
const below = ref(false)
function showTitles(event: MouseEvent | FocusEvent, date: string) {
  if (drag.value) return
  const rect = (event.currentTarget as HTMLElement).getBoundingClientRect()
  below.value = rect.top < Math.min(260, window.innerHeight - rect.bottom)
  preview.value = date
}
let timer: ReturnType<typeof setTimeout> | undefined
let direction = 0
function stopTurning() {
  clearTimeout(timer)
  direction = 0
}
function cancel() {
  stopTurning()
  drag.value = undefined
}
onBeforeUnmount(cancel)
/**
 * While dragging a range against the left/right edge, flips to the previous/next month every
 * 900 ms and extends the range to the edge of the new month.
 */
function turn() {
  if (!drag.value || !direction) return
  const month = props.month
  const edge = direction > 0 ? new Date(month.getFullYear(),month.getMonth()+1,1)
    : new Date(month.getFullYear(),month.getMonth(),0)
  drag.value.to = dateKey(edge)
  emit('turn',direction)
  timer = setTimeout(turn,900)
}
/** Starts a drag-to-select of a date range (editors only, primary button). */
function begin(event: PointerEvent, date: string) {
  if (!props.editable || event.button !== 0 || drag.value) return
  preview.value = ''
  drag.value = { pointer:event.pointerId, from:date, to:date }
  grid.value?.setPointerCapture(event.pointerId)
}
/**
 * Extends the range to the day under the pointer. Holding the pointer in the outer 4% (max
 * 28 px) of the grid starts turning the month after 600 ms.
 */
function move(event: PointerEvent) {
  if (!drag.value || event.pointerId !== drag.value.pointer || !grid.value) return
  const cell = document.elementFromPoint(event.clientX,event.clientY)?.closest<HTMLElement>('[data-date]')
  if (cell?.dataset.date && grid.value.contains(cell)) drag.value.to = cell.dataset.date
  const rect = grid.value.getBoundingClientRect()
  const edge = Math.min(28, rect.width * .04)
  const next = event.clientY < rect.top || event.clientY > rect.bottom ? 0
    : event.clientX < rect.left + edge ? -1 : event.clientX > rect.right - edge ? 1 : 0
  if (direction !== next) {
    stopTurning()
    direction = next
    if (direction) timer = setTimeout(turn,600)
  }
}
/** Ends the drag: a single day selects it, a range opens a new event for those dates. */
function finish(event: PointerEvent) {
  if (!drag.value || event.pointerId !== drag.value.pointer) return
  const [start,end] = range.value
  cancel()
  if (start !== end) emit('range',start,end)
  else emit('select',start)
}
const days = computed(() => calendarDays(props.month, props.entries).map(day => ({
  ...day,
  piket: props.showPiket ? piketForDate(props.piket, day.key) : undefined,
})))
const today = dateKey(new Date())
const week = ['Sun','Mon','Tue','Wed','Thu','Fri','Sat']
const blank = computed(() => new Date(props.month.getFullYear(),props.month.getMonth(),1).getDay())
</script>
<template>
  <div ref="grid" class="month-grid" :class="{ editable }" @pointermove="move" @pointerup="finish"
    @pointercancel="cancel" @lostpointercapture.self="cancel" @keydown.esc="cancel">
    <span v-for="day in week" :key="day" class="weekday">{{ day }}</span>
    <div v-for="(d,i) in days" :key="d.key" class="day" :data-date="d.key"
      @mouseenter="showTitles($event,d.key)" @mouseleave="preview=''"
      :style="i === 0 ? { gridColumnStart: blank+1 } : undefined">
      <button class="date-cell" :class="{ weekend:d.weekend, marked:drag && d.key >= range[0] && d.key <= range[1] }"
      @pointerdown="begin($event,d.key)" @focus="showTitles($event,d.key)" @blur="preview=''"
      @keydown.esc="preview=''"
      :aria-current="today === d.key ? 'date' : undefined"
      :aria-label="[d.key, ...d.events.map(e => e.status ? `${e.description} (${statusLabels[e.status]})` : e.description), ...d.groups.map(g => 'Group '+g), ...(d.piket ? ['Piket'] : [])].join(', ')"
      @click="(!editable || !$event.detail) && emit('select', d.key)">
      <span class="day-number">{{ d.day }}</span>
      <small v-if="d.more" class="more-count">+{{ d.more }}</small>
      <template v-for="(e,lane) in d.bars" :key="lane">
        <span v-if="e" class="strip" :class="{ first:e.start === d.key, last:e.end === d.key, upper:lane }"
          :data-tag="e.tag" :data-status="e.status || undefined">
          <span v-if="e.start === d.key || (i + blank) % 7 === 0"><template v-if="e.status === 'done'">✓ </template><template v-else-if="e.status === 'resched'">↻ </template>{{ e.description }}</span>
        </span>
      </template>
    </button>
    <ul v-if="preview === d.key && !drag && d.titles.length" class="day-titles" aria-hidden="true"
      :class="{ below, right: (i+blank)%7 >= 4 }">
      <li v-for="(title,index) in d.titles" :key="index">{{ title }}</li>
    </ul>
    <div v-if="d.piket || d.groups.length" class="groups">
      <button v-if="d.piket" type="button" class="piket-badge" data-tag="piket"
        :aria-label="'Piket ' + d.key" title="Lihat jadwal piket"
        @pointerdown.stop @click.stop="emit('piket', d.key, d.piket)">
        <Shield :size="12" aria-hidden="true" />
      </button>
      <button v-for="g in d.groups" :key="g" class="day-badge" :data-group="g" :aria-label="'WFH group '+g"
        :title="'WFH '+g" @click="emit('group',g.toLowerCase() as GroupKey)">{{ g }}</button>
    </div>
    </div>
  </div>
</template>
<style scoped>
.month-grid {
  display:grid; grid-template-columns:repeat(7,minmax(0,1fr)); row-gap:clamp(4px,1cqw,9px);
  margin:1.4rem 2% 2%; --bar:clamp(15px,3cqw,26px); --gap:clamp(3px,1cqw,8px);
}
.weekday { text-align:center; text-transform:uppercase; color:var(--muted); font-size:clamp(9px,1.5cqw,13px); padding-bottom:2cqw; }
.workspace .date-cell {
  position:relative; width:100%; display:block; padding:0; height:clamp(82px,13.4cqw,135px);
  background:var(--paper); border-radius:6px; color:var(--ink);
  box-shadow:inset 0 0 0 1px var(--day-border);
}
.day { position:relative; min-width:0; }
.month-grid { user-select:none; }
.editable .date-cell { touch-action:none; }
.workspace .day .date-cell.marked { background:var(--tint); box-shadow:inset 0 0 0 2px var(--accent); }
.workspace .weekend { background:var(--weekend); }
.workspace .date-cell:is(:enabled:hover,:focus-visible,[aria-current=date]) {
  box-shadow:inset 0 0 0 2px var(--day-focus);
}
.day-number,.day-badge { display:grid; place-items:center; border-radius:50%; }
.day-number { position:absolute; top:var(--gap); left:var(--gap); width:clamp(19px,3.4cqw,28px); aspect-ratio:1; font-size:clamp(11px,1.7cqw,14px); }
[aria-current=date] .day-number { background:#5036ef; color:white; }
.groups { position:absolute; top:calc(var(--gap) + 3px); right:var(--gap); display:flex; align-items:center; gap:2px; }
.workspace .groups .piket-badge {
  display:grid; place-items:center; padding:0; border-radius:5px;
  width:clamp(15px,2.4cqw,20px); aspect-ratio:1;
  background:var(--tint); color:var(--tone,var(--accent));
  border:1px solid color-mix(in srgb, var(--tone,var(--accent)) 45%, transparent);
}
.workspace .groups .piket-badge:hover { outline:2px solid var(--accent); }
.workspace .groups .piket-badge:not(:last-child) { margin-right:clamp(4px,0.8cqw,7px); }
.workspace .groups .day-badge { display:grid; border-radius:50%; padding:0; width:clamp(14px,2.4cqw,20px); aspect-ratio:1; font-weight:700; font-size:clamp(10px,1.4cqw,12px); }
.workspace .groups [data-group=A] { background:#ffce00; color:#684800; }
.workspace .groups [data-group=B] { background:#00dcb1; color:#064c42; }
.workspace .groups [data-group=C] { background:#52d2f5; color:#074761; }
.workspace .groups [data-group=D] { background:#c4b1fa; color:#43297b; }
.workspace .groups .day-badge:hover { outline:2px solid var(--accent); }
.strip {
  position:absolute; left:0; right:0; bottom:var(--gap); height:var(--bar); line-height:var(--bar);
  background:var(--tone,#7042ad); color:white; font-size:clamp(9px,1.32cqw,11px);
  text-align:left; overflow:hidden; white-space:nowrap; text-overflow:ellipsis;
}
.strip span { padding-left:clamp(3px,1.4cqw,14px); }
.strip:is([data-status=canceled],[data-status=tbd]) { opacity:.55; text-decoration:line-through; }
.strip.upper { bottom:calc(var(--gap) + var(--bar) + 4px); }
.strip.first { left:3px; border-radius:6px 0 0 6px; }
.strip.last { right:3px; border-top-right-radius:6px; border-bottom-right-radius:6px; }
.strip[data-tag=freeze] { background:#c2ccda; color:#192b42; box-shadow:inset 0 1px #a6b4c8,inset 0 -1px #a6b4c8; }
.workspace[data-theme=dark] .strip[data-tag=freeze] { background:#42536c; color:#fff; box-shadow:none; }
.strip[data-tag=libur] { background:#ec002c; }
.workspace[data-theme=dark] .strip:not([data-tag=freeze],[data-tag=libur]) { color:#101825; }
.more-count {
  position:absolute; bottom:calc(var(--gap) + 2 * var(--bar) + 6px); right:5px;
  background:var(--tint); color:var(--accent); border-radius:1rem; padding:1px 5px;
  font-size:13px; font-weight:700; line-height:1.25;
}
.day-titles {
  position:absolute; z-index:10; bottom:calc(100% + 4px); left:0; pointer-events:none;
  width:max-content; max-width:min(20rem,54cqw); box-sizing:border-box; overflow-wrap:anywhere;
  margin:0; padding:.6rem .85rem; list-style:none; font-size:.875rem; line-height:1.4;
  color:var(--ink); background:var(--paper); border:1px solid var(--line);
  border-radius:.65rem; box-shadow:0 4px 18px #0c1f4030;
}
.day-titles.right { left:auto; right:0; }
.day-titles.below { bottom:auto; top:calc(100% + 4px); }
.day-titles li + li { margin-top:.35rem; }
@container (max-width:600px) {
  .month-grid { margin-inline:0; }
  .month-grid:has(.day-badge:nth-child(2)) .date-cell { height:115px; }
  .groups:has(.day-badge:nth-child(2)), .groups:has(.piket-badge):has(.day-badge) { top:26px; display:grid; grid-template-columns:repeat(2,1fr); gap:3px; }
  .workspace .groups .piket-badge:not(:last-child) { margin-right:0; }
  .strip.first { left:1px; }
  .strip.last { right:1px; }
}
</style>
