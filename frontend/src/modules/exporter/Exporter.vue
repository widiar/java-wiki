<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { Download, Settings2 } from '@lucide/vue'
import { api, request, RequestError } from '../wiki/api'
import Select from '../../shared/Select.vue'
import Fields from './Fields.vue'
import Filters from './Filters.vue'
import Connections from './Connections.vue'

defineProps<{member?:boolean}>()
const managing = ref(false)
const busy = ref(false)
const error = ref('')
const sources = ref<{id:string;name:string}[]>([])
const source = ref('')
const table = ref('')
const columns = ref<{name:string;type:string}[]>([])
const fields = ref<string[]>([])
const filters = ref<{field:string;operator:string;value:string;join?:'AND'|'OR'}[]>([])
const rows = ref<(string|null)[][]>()
const query = computed(() => ({source:source.value,table:table.value,fields:fields.value,filters:filters.value}))
function reset() {
  columns.value = []
  fields.value = []
  filters.value = []
  rows.value = undefined
  error.value = ''
}
watch([source,table],reset,{flush:'sync'})
watch([fields,filters],() => { rows.value = undefined; error.value = '' },{deep:true})
async function run(action:()=>Promise<void>) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try { await action() }
  catch(e) {
    const status = e instanceof RequestError ? e.status : 0
    error.value = status === 404 ? 'Table not found or not available for export.'
      : status === 400 ? 'Check the table name, field types and filter values.'
      : status === 429 ? 'Exporter busy. Please try again shortly.'
      : 'Export request failed. Check the connection or contact a member.'
  } finally { busy.value = false }
}
function load() {
  managing.value = false
  reset()
  run(async () => {
    sources.value = await api('public/export/sources')
    source.value = sources.value[0]?.id ?? ''
  })
}
function check() {
  reset()
  run(async () => {
    columns.value = await api('public/export/columns','POST',query.value)
    if (!columns.value.length) error.value = 'No fields available.'
  })
}
function preview() {
  rows.value = undefined
  run(async () => { rows.value = await api('public/export/preview','POST',query.value) })
}
function download(format:'csv'|'xlsx') {
  run(async () => {
    const response = await request('public/export/'+format,'POST',query.value)
    const href = URL.createObjectURL(await response.blob())
    const link = document.createElement('a')
    link.href = href
    link.download = table.value.replace(/[^a-zA-Z0-9_-]/g,'_')+'.'+format
    link.click()
    setTimeout(() => URL.revokeObjectURL(href),30000)
  })
}
onMounted(load)
</script>
<template>
  <div class="export-page">
    <div class="export-bar">
      <h1>{{ managing ? 'PostgreSQL connections' : 'Database Exporter' }}</h1>
      <button v-if="member && !managing" :disabled="busy" @click="managing=true"><Settings2 :size="16"/>Connections</button>
    </div>
    <Connections v-if="managing && member" @back="load"/>
    <template v-else>
      <section v-if="sources.length" :inert="busy">
        <form class="export-lookup" @submit.prevent="check">
          <div>Connection<Select v-model="source" label="Connection" :options="sources.map(s=>({value:s.id,label:s.name}))"/></div>
          <label>Table or view<input v-model.trim="table" placeholder="Exact name without schema" required /></label>
          <button class="primary" :disabled="!table">Check table</button>
        </form>
        <template v-if="columns.length">
          <Fields v-model="fields" :columns="columns"/>
          <Filters v-model="filters" :columns="columns"/>
          <p v-if="filters.length">AND is evaluated before OR. Like matches literal text anywhere, including % and _.</p>
          <div class="export-bar">
            <button class="primary" :disabled="!fields.length" @click="preview">Preview up to 100 rows</button>
            <template v-if="rows">
              <button @click="download('csv')"><Download :size="16"/>CSV</button>
              <button @click="download('xlsx')"><Download :size="16"/>Excel (.xlsx)</button>
            </template>
          </div>
          <template v-if="rows">
            <p>{{ rows.length }} rows in preview. Downloads include all matching rows.</p>
            <div class="export-results">
              <table>
                <thead><tr><th v-for="field in fields" :key="field">{{ field }}</th></tr></thead>
                <tbody><tr v-for="(row,i) in rows" :key="i"><td v-for="(cell,j) in row" :key="j">{{ cell ?? 'NULL' }}</td></tr></tbody>
              </table>
            </div>
          </template>
        </template>
      </section>
      <p v-else-if="!busy && !error">No connections available.</p>
      <p v-if="error" role="alert">{{ error }}</p>
      <p v-if="busy" role="status">Working…</p>
    </template>
  </div>
</template>
<style>
.workspace .export-page { min-width:0; container-type:inline-size; font-size:.92rem; }
.export-page .export-bar,.export-page .export-lookup { display:flex; align-items:center; flex-wrap:wrap; gap:.6rem; justify-content:space-between; }
.export-page h1 { margin:0; font-size:1.6rem; }
.export-page input:not([type=checkbox]) { display:block; width:100%; min-width:0; box-sizing:border-box; margin:.5rem 0; }
.export-page .export-lookup { margin-block:1.25rem; padding:1rem; background:var(--panel); border:1px solid var(--line); border-radius:.8rem; }
.export-page section > p { color:var(--muted); }
.export-page .export-bar { margin-block:.75rem; }
.export-page .export-lookup > :is(div,label) { flex:1 1 14rem; min-width:0; }
.export-page .export-lookup .dms-select { margin-block:.5rem; }
.export-page .export-lookup button.primary { margin-top:1rem; }
.export-page .export-fields,.export-page .export-filters { padding-block:.75rem; border-top:1px solid var(--line); }
.export-page .export-results { overflow:auto; max-height:38vh; }
.export-results table { width:100%; border-spacing:0; }
.export-results :is(th,td) { padding:.55rem; text-align:left; min-width:6rem; max-width:24rem; overflow-wrap:anywhere; border-bottom:1px solid var(--line); }
.export-results th { position:sticky; top:0; background:var(--panel); }
.export-page [role=alert] { color:var(--ink); border-left:3px solid #dc5353; padding-left:.6rem; }
</style>
