<script setup lang="ts" generic="T">
import { computed, nextTick, onBeforeUnmount, ref, useId } from 'vue'
import { ChevronDown, Check } from '@lucide/vue'

const props = defineProps<{ options: readonly { value: T; label: string }[]; label?: string; disabled?: boolean; searchable?: boolean }>()
const model = defineModel<T>()
const id = useId()
const open = ref(false)
const active = ref(0)
const root = ref<HTMLElement>()
const list = ref<HTMLElement>()
const search = ref<HTMLInputElement>()
const query = ref('')
const matches = computed(() => {
  const term = query.value.trim().toLowerCase()
  return term ? props.options.filter(o => o.label.toLowerCase().includes(term)) : props.options
})
function filter() {
  active.value = 0
  if (list.value) list.value.scrollTop = 0
}
const current = computed(() => props.options.find(o => o.value === model.value))

function show() {
  if (props.disabled || !props.options.length) return
  query.value = ''
  active.value = Math.max(0, props.options.findIndex(o => o.value === model.value))
  open.value = true
  document.addEventListener('pointerdown', outside, true)
  nextTick(() => {
    search.value?.focus()
    list.value?.querySelector('[aria-selected=true]')?.scrollIntoView?.({ block: 'nearest' })
  })
}
function hide(focus = true) {
  open.value = false
  document.removeEventListener('pointerdown', outside, true)
  if (focus) nextTick(() => root.value?.querySelector('button')?.focus())
}
function outside(event: Event) {
  if (!root.value?.contains(event.target as Node)) hide(false)
}
function pick(index: number) {
  const option = matches.value[index]
  if (!option) return
  model.value = option.value
  hide()
}
function move(step: number) {
  if (!open.value) return show()
  if (!matches.value.length) return
  active.value = (active.value + step + matches.value.length) % matches.value.length
  nextTick(() => list.value?.children[active.value]?.scrollIntoView?.({ block: 'nearest' }))
}
/**
 * Keyboard support in the style of a native select/combobox: arrows move, Home/End jump,
 * Enter/Space pick or open, Escape closes without leaking to an enclosing dialog, Tab closes.
 * While typing in the search box, only navigation keys are handled here.
 */
function key(event: KeyboardEvent) {
  if (event.isComposing) return
  if (event.target === search.value && !['ArrowDown', 'ArrowUp', 'Enter', 'Escape', 'Tab'].includes(event.key)) return
  const actions: Record<string, () => void> = {
    ArrowDown: () => move(1), ArrowUp: () => move(-1),
    Home: () => { if (open.value) active.value = 0 },
    End: () => { if (open.value) active.value = props.options.length - 1 },
    Enter: () => (open.value ? pick(active.value) : show()),
    ' ': () => (open.value ? pick(active.value) : show()),
    Escape: () => { if (open.value) hide() },
    Tab: () => { if (open.value) hide(false) },
  }
  const action = actions[event.key]
  if (!action) return
  if (event.key !== 'Tab' && (open.value || event.key !== 'Escape')) event.preventDefault()
  if (event.key === 'Escape' && open.value) event.stopPropagation()
  action()
}
onBeforeUnmount(() => document.removeEventListener('pointerdown', outside, true))
</script>

<template>
  <div ref="root" class="dms-select" @keydown="key">
    <input v-if="searchable && open" ref="search" v-model="query" class="select-search" role="combobox"
      :aria-label="'Search ' + label" aria-expanded="true" aria-autocomplete="list" :aria-controls="id"
      :aria-activedescendant="matches.length ? id + '-' + active : undefined" autocomplete="off"
      placeholder="Search fields…" @input="filter" />
    <button v-else type="button" role="combobox" :aria-label="label" :aria-expanded="open" aria-haspopup="listbox"
      :aria-controls="id" :aria-activedescendant="open ? id + '-' + active : undefined" :disabled="disabled"
      @click="open ? hide() : show()">
      <span>{{ current?.label ?? '' }}</span><ChevronDown :size="16" aria-hidden="true" />
    </button>
    <ul v-if="open" :id="id" ref="list" role="listbox" :aria-label="label">
      <li v-if="!matches.length" role="presentation" class="no-match"><span role="status">No matching fields</span></li>
      <li v-for="(option, i) in matches" :id="id + '-' + i" :key="i" role="option" :aria-selected="option.value === model"
        @mousedown.prevent :class="{ active: i === active }" @pointerenter="active = i" @click="pick(i)">
        <Check v-if="option.value === model" :size="14" aria-hidden="true" /><span>{{ option.label }}</span>
      </li>
    </ul>
  </div>
</template>

<style>
.dms-select { position: relative; display: block; min-width: 8rem; }
div.dms-select > button[role=combobox] { width: 100%; display: flex; align-items: center; justify-content: space-between; gap: .5rem;
  padding: .5rem .7rem; border: 1px solid var(--line, #97abc2); border-radius: .5rem;
  background: var(--paper, #fff); color: var(--ink, #142e52); text-align: left; font: inherit; }
div.dms-select > button[role=combobox]:hover:not(:disabled) { border-color: var(--accent, #205bad); }
div.dms-select > button[role=combobox][aria-expanded=true] { border-color: var(--accent, #205bad); box-shadow: 0 0 0 3px var(--tint, #deecff); }
.dms-select > button span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.dms-select ul { position: absolute; z-index: 30; left: 0; right: 0; top: calc(100% + .25rem); margin: 0; padding: .25rem;
  list-style: none; max-height: 16rem; overflow-y: auto; background: var(--paper, #fff); color: var(--ink, #142e52);
  border: 1px solid var(--line, #dbe4ef); border-radius: .6rem; box-shadow: 0 .75rem 2rem #06153d26; }
.dms-select li { display: flex; align-items: center; gap: .4rem; padding: .45rem .6rem .45rem 1.6rem; border-radius: .4rem; cursor: pointer; }
.dms-select li[aria-selected=true] { padding-left: .6rem; font-weight: 600; color: var(--accent, #205bad); }
.dms-select li.active { background: var(--tint, #deecff); }
.dms-select input.select-search:not([type=checkbox]) { margin: 0; width: 100%; box-sizing: border-box; padding: .5rem .7rem; }
.dms-select li.no-match { padding: .6rem; cursor: default; color: var(--muted); }
.dms-select li span { overflow-wrap: anywhere; min-width: 0; }
</style>
