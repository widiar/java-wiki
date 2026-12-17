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
    {id:'',settings:{name:'',host:'',database:'',port:5432,schema:'',username:'',tls:true,tables:[]}}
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
  <form v-if="draft" @submit.prevent="save">
    <p>Admins and KLA users can download every row and field of the tables below. Use a read-only PostgreSQL account and views for sensitive data.</p>
    <fieldset :disabled="busy">
      <label>Public connection name<input required v-model.trim="draft.settings.name"/></label>
      <label>Host<input required v-model.trim="draft.settings.host" placeholder="db.example.org"/></label>
      <label>Port<input required type="number" min="1" max="65535" v-model.number="draft.settings.port"/></label>
      <label>Database<input required v-model.trim="draft.settings.database"/></label>
      <label>Schema<input required v-model.trim="draft.settings.schema"/></label>
      <label>Username<input required autocomplete="off" v-model.trim="draft.settings.username"/></label>
      <label>Password<input required type="password" autocomplete="new-password" v-model="password" placeholder="Required on every save"/></label>
      <label><input type="checkbox" v-model="draft.settings.tls"/> Verify TLS certificate and host</label>
      <label class="tables">Allowed tables or views, one exact name per line<textarea required rows="4" v-model="tables"></textarea></label>
    </fieldset>
    <p v-if="!draft.settings.tls">TLS is disabled. Data and credentials may travel unencrypted.</p>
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
fieldset { display:grid; grid-template-columns:repeat(auto-fit,minmax(min(100%,14rem),1fr)); gap:.5rem 1rem; border:0; padding:0; min-width:0; align-items:center; }
.tables { grid-column:1/-1; }
textarea { display:block; width:100%; box-sizing:border-box; margin-top:.4rem; }
.source { padding:.8rem 0; border-bottom:1px solid var(--line); }
.source span { flex:1; color:var(--muted); }
</style>
