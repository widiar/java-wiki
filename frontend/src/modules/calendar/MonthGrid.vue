<script setup lang="ts">
import { computed } from 'vue'
import { dateKey, monthDays, type Entry } from './calendar'
const props = defineProps<{ month: Date; entries: Entry[] }>()
defineEmits<{ select: [date: string] }>()
const days = computed(() => monthDays(props.month, props.entries))
const today = dateKey(new Date())
const week = ['Sun','Mon','Tue','Wed','Thu','Fri','Sat']
const blank = computed(() => new Date(props.month.getFullYear(),props.month.getMonth(),1).getDay())
</script>
<template>
  <div class="month-grid">
    <span v-for="day in week" :key="day" class="weekday">{{ day }}</span>
    <span v-for="i in blank" :key="'pad'+i" class="pad"></span>
    <button v-for="d in days" :key="d.key" class="date-cell" :class="{ weekend:d.weekend }"
      :aria-current="today === d.key ? 'date' : undefined" :aria-label="d.key + ', ' + d.events.length + ' events'"
      @click="$emit('select', d.key)">
      <span class="day-number">{{ d.day }}</span>
      <span v-if="d.events.length" :data-tag="d.events[0].tag" class="day-badge">{{ d.events[0].tag === 'wfh' ? d.events[0].description.slice(-1) : d.events[0].tag[0].toUpperCase() }}</span>
      <span class="strips">
        <span v-for="(e,i) in d.events.slice(0,2)" :key="i" :data-tag="e.tag" :title="e.description"
          :class="{ first: e.start === d.key, last: e.end === d.key }">{{ e.description }}</span>
        <small v-if="d.events.length>2">+{{ d.events.length-2 }} more</small>
      </span>
    </button>
    <span v-for="i in (7-(blank+days.length)%7)%7" :key="'end'+i" class="pad"></span>
  </div>
</template>
<style scoped>
.month-grid { display:grid; grid-template-columns:repeat(7,minmax(0,1fr)); gap:1px; border:1px solid var(--line); background:var(--line); border-radius:.9rem; overflow:hidden; }
.weekday,.pad { background:var(--panel); color:var(--muted); }
.weekday { padding:.7rem 0; text-align:center; font-size:.8rem; font-weight:600; }
.workspace .date-cell { display:block; position:relative; padding:0; height:clamp(7rem,13vh,10rem); background:var(--paper); border-radius:0; text-align:left; font-size:.86rem; }
.workspace .weekend { background:color-mix(in srgb,var(--panel) 75%,var(--paper)); color:var(--muted); }
.workspace .date-cell:is(:hover,:focus-visible) { background:var(--tint); outline:2px solid var(--accent); outline-offset:-2px; }
.day-number,.day-badge { position:absolute; display:grid; place-items:center; border-radius:50%; }
.day-number { top:.35rem; left:.35rem; height:1.75rem; width:1.75rem; font-weight:600; }
[aria-current=date] .day-number { background:var(--accent); color:var(--paper); }
.day-badge { top:.55rem; right:.6rem; background:var(--tone); color:var(--paper); width:1.2rem; height:1.2rem; font-size:.68rem; font-weight:700; }
.strips { position:absolute; inset:2.5rem 0 auto; display:grid; gap:.2rem; font-size:.73rem; font-weight:600; }
.strips span { background:color-mix(in srgb,var(--tone) 14%,var(--paper)); color:var(--tone); padding:.22rem .4rem; text-overflow:ellipsis; overflow:hidden; white-space:nowrap; }
.first { margin-left:.25rem; border-radius:.35rem 0 0 .35rem; }
.last { margin-right:.25rem; border-end-end-radius:.35rem; border-start-end-radius:.35rem; }
.strips small { padding-left:.4rem; color:var(--muted); }
@container (max-width: 38rem) {
  .day-badge { display:none; }
  .workspace .date-cell { height:5.6rem; }
  .strips span { font-size:.6rem; padding:.1rem; }
  .strips small { font-size:.5rem; padding:0; }
}
</style>
