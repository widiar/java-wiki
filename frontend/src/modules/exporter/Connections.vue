<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api, RequestError } from '../wiki/api'
import Modal from '../../shared/Modal.vue'
type Settings = { name:string; host:string; database:string; port:number; schema:string; username:string; tls:boolean; tables:string[] }
type Config = { id:string; settings:Settings }
const emit = defineEmits<{back:[]}>()
const items = ref<Config[]>([])
const draft = ref<Config>()
const password = ref('')
const tables = ref('')
const deleting = ref<Config>()
const busy = ref(false)
const error = ref('')
function edit(item?:Config) {
  error.value = password.value = ''
  draft.value = item ? {id:item.id,settings:{...item.settings}} :
    {id:'',settings:{name:'',host:'',database:'',port:5432,schema:'',username:'',tls:false,tables:[]}}
  tables.value = draft.value.settings.tables.join('\n')
}
async function run(action?:()=>Promise<unknown>) {
  busy.value = true
  error.value = ''
  try {
    await action?.()
    password.value = ''
    draft.value = deleting.value = undefined
    items.value = await api('export/connections')
  } catch(e) {
    deleting.value = undefined
    error.value = e instanceof RequestError && e.status === 503
      ? 'Check the server encryption key (DMS_EXPORT_KEY).' : 'Unable to update connections. Check your settings and session.'
  } finally { busy.value = false }
}
function save() {
  const item = draft.value!
  item.settings.tables = [...new Set(tables.value.split('\n').map(t => t.trim()).filter(Boolean))]
  run(() => api('export/connections','POST',{id:item.id || null,settings:item.settings,password:password.value}))
}
onMounted(() => run())
</script>
<template>
  <p v-if="error" role="alert">{{ error }}</p>
  <form v-if="draft" class="connection-form" @submit.prevent="save">
    <fieldset :disabled="busy">
      <legend>{{ draft.id ? 'Edit connection' : 'New connection' }}</legend>
      <label class="wide">Public connection name<input required v-model.trim="draft.settings.name" placeholder="Reporting database"/></label>
      <div class="wide server">
        <label>Host<input required v-model.trim="draft.settings.host" placeholder="db.example.org"/></label>
        <label>Port<input required type="number" min="1" max="65535" v-model.number="draft.settings.port"/></label>
      </div>
      <label>Database<input required v-model.trim="draft.settings.database"/></label>
      <label>Schema<input required v-model.trim="draft.settings.schema"/></label>
      <label>Username<input required autocomplete="off" v-model.trim="draft.settings.username"/></label>
      <label>Password<input required type="password" autocomplete="new-password" v-model="password" placeholder="Required on every save"/></label>
      <button type="button" class="wide tls" role="switch" :aria-checked="draft.settings.tls"
        @click="draft.settings.tls = !draft.settings.tls">
        <span class="track" aria-hidden="true"></span>
        Verify TLS certificate and host
        <strong aria-hidden="true">{{ draft.settings.tls ? 'On' : 'Off' }}</strong>
      </button>
      <p v-if="!draft.settings.tls" class="wide" role="alert">TLS is disabled. Data and credentials may travel unencrypted.</p>
    </fieldset>
    <fieldset :disabled="busy">
      <legend>Export access</legend>
      <p class="wide" id="export-access">Admins and KLA users can download every row and field from the tables listed here. Use a read-only PostgreSQL account and views for sensitive data.</p>
      <label class="wide">Allowed tables or views
        <textarea required rows="4" v-model="tables" aria-describedby="export-access table-hint"></textarea>
        <small id="table-hint">Enter one exact name per line.</small>
      </label>
    </fieldset>
    <div class="dms-actions">
      <button type="button" :disabled="busy" @click="draft=undefined; password=''; error=''">Cancel</button>
      <button class="primary" :disabled="busy || !tables.trim()">Save and publish</button>
    </div>
  </form>
  <template v-else>
    <div class="export-bar">
      <button :disabled="busy" @click="emit('back')">Back to export</button>
      <button class="primary" :disabled="busy" @click="edit()">New connection</button>
    </div>
    <div class="export-bar source" v-for="item in items" :key="item.id">
      <strong>{{ item.settings.name }}</strong>
      <span>{{ item.settings.database }} · {{ item.settings.schema }}</span>
      <button :disabled="busy" @click="edit(item)">Edit</button>
      <button :disabled="busy" @click="deleting=item">Remove</button>
    </div>
    <Modal v-if="deleting" title="Remove connection?" :busy="busy" @cancel="deleting=undefined">
      <p>Remove {{ deleting.settings.name }} from the exporter? The external database will stay unchanged.</p>
      <div class="dms-actions">
        <button :disabled="busy" @click="deleting=undefined">Cancel</button>
        <button class="primary" :disabled="busy" @click="run(() => api('export/connections/'+deleting?.id,'DELETE'))">Remove</button>
      </div>
    </Modal>
  </template>
</template>
<style scoped>
.connection-form {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 1.25rem;
  max-width: 48rem;
  margin-top: 1.5rem;
  padding: clamp(1rem, 3cqi, 1.75rem);
  background: var(--panel);
  border: 1px solid var(--line);
  border-radius: .85rem;
}
fieldset, .server { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 1rem; min-width: 0; }
fieldset { border: 0; padding: 0; margin: 0; }
legend { padding: 0 0 .85rem; font-size: 1.08rem; font-weight: 650; }
.wide { grid-column: 1 / -1; }
.server { grid-template-columns: minmax(0, 1fr) 8rem; }
label { display: grid; min-width: 0; gap: .4rem; font-weight: 500; }
.connection-form input:not([type=checkbox]), textarea {
  width: 100%; box-sizing: border-box; margin: 0; padding: .65rem .75rem; font-weight: 400;
}
textarea { resize: vertical; min-height: 5rem; }
.connection-form .tls { justify-self: start; padding: .3rem 0; text-align: left; font: inherit; cursor: pointer; }
.tls strong { color: var(--muted); font-size: .85rem; }
.track { flex: none; width: 2.4rem; padding: .18rem; box-sizing: border-box; border-radius: 2rem; background: var(--muted); }
.track::before { content: ''; display: block; width: 1rem; height: 1rem; border-radius: 50%; background: var(--paper); }
.tls[aria-checked=true] .track { background: var(--accent); }
.tls[aria-checked=true] .track::before { margin-left: auto; }
p, small { margin: 0; line-height: 1.5; color: var(--muted); font-weight: 400; }
.dms-actions { flex-wrap: wrap; margin: 0; padding-top: 1rem; border-top: 1px solid var(--line); }
@container (max-width: 36rem) {
  fieldset, .server { grid-template-columns: minmax(0, 1fr); }
}
.source { padding:.8rem 0; border-bottom:1px solid var(--line); }
.source span { flex:1; color:var(--muted); }
</style>
