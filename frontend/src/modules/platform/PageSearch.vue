<script setup lang="ts">
import { computed, ref, nextTick, watch } from 'vue'
import Modal from '../../shared/Modal.vue'
import { pageHref, type Item } from '../wiki/tree'
const props = defineProps<{ pages: Item[]; spaces: { id: number; name: string }[] }>()
const emit = defineEmits<{ close: [] }>()
const query = ref('')
const active = ref(0)
const list = ref<HTMLElement>()
const names = computed(() => new Map(props.spaces.map(s => [s.id,s.name])))
const results = computed(() => {
  const term = query.value.trim().toLowerCase()
  return props.pages.filter(p => (p.title + ' ' + names.value.get(p.space)).toLowerCase().includes(term))
})
watch(results, () => { active.value = 0; if (list.value) list.value.scrollTop = 0 })
function step(delta: number) {
  const count = results.value.length
  if (!count) return
  active.value = (active.value + delta + count) % count
  nextTick(() => list.value?.children[active.value]?.scrollIntoView?.({ block: 'nearest' }))
}
function choose(item?: Item) {
  if (!item) return
  emit('close')
  location.hash = pageHref(item)
}
</script>
<template>
  <Modal title="Search pages" @cancel="emit('close')">
    <input autofocus type="search" placeholder="Page title or space" aria-label="Search pages" v-model="query"
      role="combobox" aria-controls="page-results" aria-expanded="true" :aria-activedescendant="results.length ? 'hit-'+active : undefined"
      @keydown.down.prevent="step(1)" @keydown.up.prevent="step(-1)" @keydown.enter.prevent="choose(results[active])" />
    <div ref="list" id="page-results" role="listbox">
      <div v-for="(item,i) in results" :key="item.id" :id="'hit-'+i" role="option" :aria-selected="i===active"
        @pointermove="active=i" @click="choose(item)">
        {{ item.title }}<small>{{ names.get(item.space) }}</small>
      </div>
    </div>
    <p v-if="!results.length" role="status">No matching pages.</p>
    <div class="dms-actions"><button @click="emit('close')">Close</button></div>
  </Modal>
</template>
<style scoped>
#page-results { overflow: auto; max-height: 48dvh; }
[role=option] { padding: .6rem; cursor: pointer; border-radius: .5rem; overflow-wrap: anywhere; }
[aria-selected=true] { background: var(--tint); color: var(--accent); }
small { display: block; color: var(--muted); }
</style>
