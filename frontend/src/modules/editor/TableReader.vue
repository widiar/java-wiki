<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { EditorState } from '@tiptap/pm/state'
import { Decoration, DecorationSet, EditorView } from '@tiptap/pm/view'
import type { Node } from '@tiptap/pm/model'
import { ArrowDownAZ, ArrowUpAZ, Maximize, Minimize, RotateCcw, Search, X } from '@lucide/vue'
import { compare, projectTable, tableData, type Filters, type Sort } from './tableData'

const props = defineProps<{ table: Node; parentView: EditorView; index: number }>()
const data = tableData(props.table)
const query = ref('')
const flat = ref(false)
const sort = ref<Sort>()
const filters = ref<Filters>(new Map())
const projection = computed(() => projectTable(data, filters.value, query.value, sort.value, flat.value))
const root = ref<HTMLElement>()
const host = ref<HTMLElement>()
const expanded = ref(false)
const fullscreen = ref(false)
const dialog = ref<HTMLDialogElement>()
const opened = ref(false)
const grouped = data.rows.some(r => r.cells.some(c => c.node.attrs.rowspan > 1))
const column = ref(0)
const search = ref('')
const draft = ref(new Set<string>())
const values = computed(() => Array.from(new Set(data.rows.map(row => row.cells[column.value].text))).sort(compare))
const matches = computed(() => values.value.filter(v => v.toLowerCase().includes(search.value.trim().toLowerCase())))
const checked = computed(() => matches.value.length > 0 && matches.value.every(v => draft.value.has(v)))

function open(index: number, button: HTMLElement) {
  column.value = index
  search.value = ''
  draft.value = new Set(filters.value.get(index) ?? values.value)
  const box = button.getBoundingClientRect()
  const el = dialog.value!
  opened.value = true
  nextTick(() => {
    el.showModal()
    el.style.left = Math.max(8, Math.min(box.right - el.offsetWidth, innerWidth - el.offsetWidth - 8)) + 'px'
    el.style.top = Math.max(8, Math.min(box.bottom + 4, innerHeight - el.offsetHeight - 8)) + 'px'
  })
}
function toggleAll() {
  const remove = checked.value
  for (const value of matches.value) {
    if (remove) draft.value.delete(value)
    else draft.value.add(value)
  }
}
function apply() {
  if (draft.value.size === values.value.length) filters.value.delete(column.value)
  else filters.value.set(column.value, new Set(draft.value))
  dialog.value?.close()
}
function order(direction: 1 | -1) {
  sort.value = { column: column.value, direction }
  dialog.value?.close()
}
function reset() {
  filters.value.clear()
  query.value = ''
  flat.value = false
  sort.value = undefined
  root.value!.style.width = root.value!.style.height = ''
}

// shortcut: keyed by position on the page, so adding a table above shifts saved sizes; use a table id if that matters.
const sizeKey = 'dms-table-size:' + location.hash + ':' + props.index
function restoreSize() {
  try {
    const { width, height } = JSON.parse(localStorage.getItem(sizeKey) ?? '{}')
    Object.assign(root.value!.style, { width: width ?? '', height: height ?? '' })
  } catch { /* Keep the default size */ }
}
// The browser's resize handle writes the dragged size to the inline style.
const sizeObserver = new MutationObserver(() => {
  const { width, height } = root.value!.style
  try {
    if (width || height) localStorage.setItem(sizeKey, JSON.stringify({ width, height }))
    else localStorage.removeItem(sizeKey)
  } catch { /* Storage unavailable: the size lasts until reload */ }
})
function changed() { fullscreen.value = document.fullscreenElement === root.value }
async function toggleFullscreen() {
  if (fullscreen.value) return document.exitFullscreen()
  if (!expanded.value && root.value?.requestFullscreen) {
    try { await root.value.requestFullscreen(); return } catch { /* In-page fallback */ }
  }
  expanded.value = !expanded.value
}

// Render a separate read-only document so rich cells retain their node views and
// the page's saved order, selection, undo stack and Excel export never change.
let reader: EditorView | undefined
function render() {
  const table = projection.value
  const doc = table.type.schema.topNodeType.create(null, table)
  const widgets: Decoration[] = []
  let column = 0
  table.firstChild!.forEach((cell, offset) => {
    for (let i = 0; i < cell.attrs.colspan; i++) {
      const index = column++
      const direction = sort.value?.column === index ? sort.value.direction : 0
      const filtered = filters.value.has(index)
      const button = document.createElement('button')
      button.type = 'button'
      button.className = 'column-filter'
      button.classList.toggle('active', filtered || !!direction)
      button.setAttribute('aria-label', 'Filter and sort ' + data.labels[index])
      button.setAttribute('aria-haspopup', 'dialog')
      button.title = data.labels[index] + (filtered ? ' · Filtered' : '')
      button.setAttribute('aria-description', [filtered && 'Filtered', direction === 1 && 'Ascending', direction === -1 && 'Descending'].filter(Boolean).join(', '))
      button.textContent = (cell.attrs.colspan > 1 ? String(index + 1) + ' ' : '') +
        (filtered ? '● ' : '') + (direction === 1 ? '↑' : direction === -1 ? '↓' : '▾')
      button.onclick = () => open(index, button)
      // The document starts with the opening table, row and cell tokens.
      widgets.push(Decoration.widget(3 + offset, button, { side: -1, stopEvent: () => true }))
    }
  })
  const decorations = DecorationSet.create(doc, widgets)
  const config = {
    state: EditorState.create({ doc }), editable: () => false,
    nodeViews: props.parentView.props.nodeViews, markViews: props.parentView.props.markViews,
    decorations: () => decorations,
  }
  if (reader) reader.update(config)
  else reader = new EditorView(host.value!, config)
}
onMounted(() => {
  render()
  restoreSize()
  sizeObserver.observe(root.value!, { attributeFilter: ['style'] })
  document.addEventListener('fullscreenchange', changed)
})
watch(projection, render)
onBeforeUnmount(() => {
  reader?.destroy()
  sizeObserver.disconnect()
  document.removeEventListener('fullscreenchange', changed)
})
</script>

<template>
  <section ref="root" class="data-table" :class="{ expanded }" @keydown.esc="!dialog?.open && (expanded = false)">
    <div class="table-controls">
      <label><Search :size="15" /><input v-model="query" type="search" aria-label="Search table" placeholder="Search table" /></label>
      <small role="status">{{ projection.childCount - 1 }} of {{ data.rows.length }} rows</small>
      <button type="button" :aria-pressed="flat" @click="flat = !flat">Flat view</button>
      <button type="button" aria-label="Reset table" title="Reset table" @click="reset"><RotateCcw :size="16" />Reset</button>
      <button type="button" :aria-label="fullscreen || expanded ? 'Exit fullscreen' : 'Fullscreen table'" @click="toggleFullscreen">
        <component :is="fullscreen || expanded ? Minimize : Maximize" :size="16" />
      </button>
    </div>
    <div ref="host" class="table-result" />
    <p v-if="projection.childCount === 1" class="empty">No matching rows</p>
    <dialog ref="dialog" class="column-dialog" @close="opened = false" :aria-label="'Filter ' + data.labels[column]" @click.self="dialog?.close()">
      <div v-if="opened">
        <div class="title"><strong>{{ data.labels[column] }}</strong><button type="button" aria-label="Close filter" @click="dialog?.close()"><X :size="15" /></button></div>
        <button type="button" :aria-pressed="sort?.column === column && sort.direction === 1" @click="order(1)"><ArrowDownAZ :size="16" />Sort ascending</button>
        <button type="button" :aria-pressed="sort?.column === column && sort.direction === -1" @click="order(-1)"><ArrowUpAZ :size="16" />Sort descending</button>
        <button v-if="sort?.column === column" type="button" @click="sort = undefined; dialog?.close()">Clear sort</button>
        <small v-if="!flat && grouped">Groups sort by their first visible row.</small>
        <input v-model="search" type="search" placeholder="Search values" aria-label="Search values" />
        <label><input type="checkbox" :checked="checked" :disabled="!matches.length" @change="toggleAll" />Select all</label>
        <div class="options">
          <label v-for="value in matches" :key="value"><input v-model="draft" type="checkbox" :value="value" />{{ value || '(Blank)' }}</label>
          <small v-if="!matches.length">No matching values</small>
        </div>
        <div class="actions">
          <button type="button" @click="filters.delete(column); dialog?.close()">Clear filter</button>
          <button type="button" class="primary" @click="apply">Apply</button>
        </div>
      </div>
    </dialog>
  </section>
</template>

<style>
.data-table { display:flex; flex-direction:column; min-width:min(100%,16rem); margin:1rem 0; padding-bottom:1rem; overflow:hidden; resize:both; background:var(--paper); color:var(--ink); }
.data-table[style*=height] { min-height:12rem; }
.data-table:fullscreen,.data-table.expanded { margin:0; padding:1rem; overflow:auto; resize:none; }
.data-table.expanded { position:fixed; inset:0; z-index:1000; width:auto !important; height:auto !important; }
.table-controls,.column-dialog :is(.title,.actions,label) { display:flex; gap:.45rem; align-items:center; }
.table-controls { flex-wrap:wrap; padding:.45rem; background:var(--panel); border:1px solid var(--line); border-radius:.6rem .6rem 0 0; font-size:.86rem; }
.table-controls label { display:flex; align-items:center; gap:.4rem; min-width:0; padding:0 .55rem; background:var(--paper); border:1px solid var(--line); border-radius:.45rem; }
.workspace .table-controls input[type=search] { border:0; margin:0; padding:.45rem 0; min-width:0; width:11rem; background:transparent; color:inherit; }
.table-controls small { color:var(--muted); margin-right:auto; white-space:nowrap; font-size:.8rem; }
.workspace .data-table button[aria-pressed=true],.workspace .column-filter.active { color:var(--accent); background:var(--tint); box-shadow:inset 0 0 0 1px var(--accent); }
.workspace button.column-filter { display:inline-flex; float:right; justify-content:center; padding:.1rem .35rem; margin:0 .1rem; min-width:1.5rem; color:inherit; font-size:.88rem; }
.tiptap[contenteditable=false] .sticky-table { max-height:65dvh; overflow:auto; }
.tiptap[contenteditable=false] .sticky-table > table > tbody > tr:first-child { position:sticky; top:0; z-index:2; }
.data-table:is(:fullscreen,.expanded,[style*=height]) .table-result { flex:1; min-height:0; overflow:auto; }
.data-table:is(:fullscreen,.expanded,[style*=height]) .table-result > .ProseMirror > .tableWrapper { max-height:none; overflow:visible; }
.data-table .empty { text-align:center; color:var(--muted); }
.column-dialog { position:fixed; inset:auto; margin:0; padding:0; width:min(18rem,calc(100vw - 1rem)); max-height:calc(100dvh - 1rem); background:var(--paper); color:var(--ink); border:1px solid var(--line); border-radius:.75rem; box-shadow:0 .5rem 2rem #10284830; font-size:.9rem; }
.column-dialog::backdrop { background:transparent; }
.column-dialog > div { display:grid; padding:.7rem; gap:.2rem; }
.column-dialog :is(.title,.actions) { justify-content:space-between; }
.column-dialog :is(.title,label) { overflow-wrap:anywhere; padding:.25rem; }
.column-dialog .options { max-height:30dvh; overflow:auto; border-block:1px solid var(--line); margin:.25rem 0; }
.column-dialog small { color:var(--muted); }
.workspace .column-dialog input[type=search] { padding:.5rem; border-radius:.4rem; margin:.35rem 0; background:var(--paper); color:inherit; border:1px solid var(--line); width:100%; }
</style>
