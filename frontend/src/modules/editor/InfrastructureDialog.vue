<script setup lang="ts">
import { computed, ref, watch, onMounted, onBeforeUnmount } from 'vue'
import { Server, KeyRound, Plus, Trash2, ArrowUp, ArrowDown, Eye, EyeOff } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import { infrastructureIcons, fields, server, type Credential, type InfrastructureData } from './infrastructure'

const props = defineProps<{ initial?: InfrastructureData }>()
const emit = defineEmits<{ save: [data: InfrastructureData]; cancel: [] }>()
const draft = ref<InfrastructureData>(props.initial ? JSON.parse(JSON.stringify(props.initial))
  : { showSsh: true, icon: 'Server', title: '', servers: [server('1')], accounts: [] })
const accounts = ref(false)
const show = ref('')
function hide() { show.value = '' }
// A revealed secret hides again after 15 s or when the tab goes to the background.
watch(show, (field, _, cleanup) => {
  if (!field) return
  const timer = window.setTimeout(hide, 15000)
  cleanup(() => clearTimeout(timer))
})
onMounted(() => document.addEventListener('visibilitychange', hide))
onBeforeUnmount(() => document.removeEventListener('visibilitychange', hide))
let nextId = Math.max(...draft.value.servers.map(s => +s.id)) + 1
function move(index: number, step: number) {
  const servers = draft.value.servers
  servers.splice(index + step, 0, servers.splice(index, 1)[0])
}
/** Removes a server and unassigns it from every account. */
function remove(id: string) {
  draft.value.servers = draft.value.servers.filter(s => s.id !== id)
  for (const account of draft.value.accounts) account.ids = account.ids.filter(value => value !== id)
}
function addAccount() {
  draft.value.accounts.push({ label: '', ids: draft.value.servers.map(s => s.id), usernameShared: false, passwordShared: false, username: {}, password: {} })
}
/** Value slots of an account field: ['all'] when shared, else one per assigned server id. */
function keys(a: Credential, field: typeof fields[number]) {
  if (field === 'password' && a.noPassword) return []
  return a[field === 'username' ? 'usernameShared' : 'passwordShared'] ? ['all'] : a.ids
}
function name(id: string) {
  if (id === 'all') return 'Shared'
  const s = draft.value.servers.find(item => item.id === id)
  return s ? [s.env, s.host].join(' · ') : ''
}
const invalidServer = computed(() => !draft.value.title.trim() || draft.value.servers.some(s =>
  !s.host.trim() || !s.env.trim() || (s.port && (!/^\d{1,5}$/.test(s.port) || +s.port < 1 || +s.port > 65535))))
const invalidFields = computed(() => draft.value.servers.some(s =>
  s.customFields?.some(f => !f.label.trim() || !f.value.trim())))
const invalidAccount = computed(() => draft.value.accounts.some(a => !a.label.trim() || !a.ids.length ||
  fields.some(field => keys(a, field).some(id => !a[field][id]?.trim()))))
/** Emits a copy with only the slots in use, so stale per-server or shared values are dropped. */
function save() {
  if (invalidServer.value || invalidFields.value || invalidAccount.value) return
  const data: InfrastructureData = JSON.parse(JSON.stringify(draft.value))
  for (const account of data.accounts) {
    if (account.noPassword) account.passwordShared = false
    for (const field of fields) {
      account[field] = Object.fromEntries(keys(account, field).map(id => [id, account[field][id]]))
    }
  }
  emit('save', data)
}
</script>
<template>
  <Modal class="infra-dialog" :title="initial ? 'Edit infrastructure' : 'New infrastructure'" :icon="infrastructureIcons[draft.icon ?? 'Server']" @cancel="emit('cancel')">
    <form autocomplete="off" @submit.prevent="save" @keydown.stop>
      <div class="infra-body">
        <label>Title<input v-model="draft.title" autofocus required placeholder="Server Batch" /></label>
        <div class="infra-icons" role="group" aria-label="Block icon">
          <button v-for="(icon,name) in infrastructureIcons" :key="name" type="button"
            :aria-pressed="(draft.icon ?? 'Server') === name" @click="draft.icon = name">
            <component :is="icon" :size="16" />{{ name }}
          </button>
        </div>
        <button type="button" class="infra-switch" role="switch" :aria-checked="draft.showSsh !== false"
          @click="draft.showSsh = draft.showSsh === false">
          Show Copy SSH<span aria-hidden="true"></span>
        </button>
        <div class="infra-tabs">
          <button type="button" :aria-pressed="!accounts" @click="accounts = false; show = ''"><Server :size="16" />Servers ({{ draft.servers.length }})</button>
          <button type="button" :aria-pressed="accounts" @click="accounts = true"><KeyRound :size="16" />Credentials ({{ draft.accounts.length }})</button>
        </div>
        <template v-if="!accounts">
          <small>Server details and notes are visible to everyone who can read the page. Enter secrets only in Credentials.</small>
          <fieldset v-for="(s,i) in draft.servers" :key="s.id">
            <div class="infra-buttons">
              <b>Server {{ i + 1 }}</b>
              <button type="button" aria-label="Move server up" :disabled="!i" @click="move(i,-1)"><ArrowUp :size="15" /></button>
              <button type="button" aria-label="Move server down" :disabled="i === draft.servers.length - 1" @click="move(i,1)"><ArrowDown :size="15" /></button>
              <button type="button" aria-label="Remove server" :disabled="draft.servers.length === 1" @click="remove(s.id)"><Trash2 :size="15" /></button>
            </div>
            <div class="infra-columns">
              <label>Environment<input v-model.trim="s.env" required placeholder="DEV, UAT, PROD" /></label>
              <label>Hostname<input v-model.trim="s.host" required placeholder="batch-dev-01" /></label>
              <label>IP address<input v-model.trim="s.ip" placeholder="192.0.2.0/24" /></label>
              <label>Port<input v-model.trim="s.port" inputmode="numeric" placeholder="22" /></label>
            </div>
            <small>IPv4: /0–/32 is CIDR. Use 10.8.43.202/203 for two addresses.</small>
            <label>DNS<input v-model.trim="s.dns" placeholder="batch.example.com" /></label>
            <div v-for="(field,j) in s.customFields" :key="j" class="infra-buttons">
              <label>Field name<input v-model.trim="field.label" required placeholder="Service" /></label>
              <label>Value<input v-model.trim="field.value" required placeholder="Service name" /></label>
              <button type="button" aria-label="Remove field" @click="s.customFields?.splice(j,1)"><Trash2 :size="15" /></button>
            </div>
            <button type="button" @click="(s.customFields ??= []).push({ label: '', value: '' })"><Plus :size="16" />Add field</button>
            <label>Notes<textarea v-model="s.notes" rows="2" placeholder="Optional note" /></label>
            <button type="button" class="infra-switch" role="switch" :aria-label="'Active server ' + (i + 1)"
              :aria-checked="!!s.active" @click="s.active = !s.active">
              {{ s.active ? 'Active' : 'Passive' }}<span aria-hidden="true"></span>
            </button>
          </fieldset>
          <button type="button" @click="draft.servers.push(server(String(nextId++)))"><Plus :size="16" />Add server</button>
        </template>
        <template v-else>
          <small>Only admins can view usernames and passwords. Labels are visible to page readers.</small>
          <fieldset v-for="(a,i) in draft.accounts" :key="i">
            <div class="infra-buttons">
              <b>Account {{ i+1 }}</b>
              <button type="button" aria-label="Remove account" @click="draft.accounts.splice(i,1); show = ''"><Trash2 :size="16" /></button>
            </div>
            <label>Account label<input v-model="a.label" required placeholder="Application, Support, Read Only" /></label>
            <b>Assign to</b>
            <label v-for="(s,j) in draft.servers" :key="s.id" class="check">
              <input v-model="a.ids" type="checkbox" :value="s.id" @change="show = ''" />{{ s.host ? name(s.id) : 'Server ' + (j+1) }}
            </label>
            <div class="infra-columns">
              <label class="check"><input v-model="a.usernameShared" type="checkbox" @change="show = ''" />Share username</label>
              <label class="check"><input v-model="a.passwordShared" :disabled="a.noPassword" type="checkbox" @change="show = ''" />Share password</label>
            </div>
            <label class="check"><input v-model="a.noPassword" type="checkbox" @change="hide" />No password</label>
            <template v-for="field in fields" :key="field">
              <label v-for="id in keys(a, field)" :key="id" class="secret-input">
                {{ name(id) }} · {{ field }}
                <input v-model="a[field][id]" :type="show === i+field+id ? 'text' : 'password'" autocomplete="new-password" required spellcheck="false" />
                <button type="button" @click="show = show === i+field+id ? '' : i+field+id" :aria-label="'Toggle '+field">
                  <component :is="show === i+field+id ? EyeOff : Eye" :size="16" />
                </button>
              </label>
            </template>
          </fieldset>
          <button type="button" @click="addAccount"><Plus :size="16" />Add account</button>
        </template>
        <small v-if="invalidServer">Enter a title, environment and hostname. Ports must be between 1 and 65535.</small>
        <small v-else-if="invalidFields">Enter a name and value for each extra field or remove it.</small>
        <small v-else-if="invalidAccount">Check Credentials. Each account needs a label, server, username and either a password or No password.</small>
      </div>
      <div class="dms-actions">
        <button type="button" @click="emit('cancel')">Cancel</button>
        <button type="submit" class="primary" :disabled="invalidServer || invalidFields || invalidAccount">{{ initial ? 'Apply' : 'Insert' }}</button>
      </div>
    </form>
  </Modal>
</template>
<style>
.dms-modal.infra-dialog { width:min(37rem,94vw); max-height:90dvh; overflow:hidden; padding:0; }
.dms-modal.infra-dialog[open] { display:flex; flex-direction:column; }
.dms-modal.infra-dialog > h2 { flex:none; margin:0; padding:1rem 1.25rem; border-bottom:1px solid var(--line); }
.workspace .infra-dialog form { display:flex; flex-direction:column; flex-wrap:nowrap; align-items:stretch; gap:0; min-height:0; }
.infra-body { overflow:auto; overscroll-behavior:contain; min-height:0; padding:1rem 1.25rem; display:grid; grid-template-columns:minmax(0,1fr); gap:.65rem; }
.workspace .infra-dialog .infra-switch { width:100%; justify-content:space-between; padding:.45rem 0; font-size:.85rem; }
.infra-switch span { width:2.25rem; padding:.18rem; border-radius:2rem; background:var(--muted); }
.infra-switch span::before { content:''; display:block; width:1rem; height:1rem; border-radius:50%; background:white; }
.infra-switch[aria-checked=true] span { background:#15804b; }
.infra-switch[aria-checked=true] span::before { margin-left:auto; }
.infra-dialog textarea { display:block; margin-top:.5rem; width:100%; resize:vertical; }

.infra-dialog fieldset { border:1px solid var(--line); background:var(--panel); padding:1rem; margin:0; border-radius:.8rem; min-width:0; }
.infra-dialog label,.infra-dialog b { display:block; font-size:.85rem; overflow-wrap:anywhere; }
.infra-tabs,.infra-columns { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:.6rem; }
.infra-tabs button { justify-content:center; }
.infra-icons { display:flex; flex-wrap:wrap; gap:.3rem; }
.infra-icons button { font-size:.82rem; }
.infra-icons [aria-pressed=true],.infra-tabs [aria-pressed=true] { background:var(--tint); color:var(--accent); }
.infra-dialog .infra-buttons,.infra-dialog label.check { display:flex; align-items:center; gap:.45rem; margin:.4rem 0; }
.infra-buttons b { flex:1; }
.infra-buttons label { flex:1; min-width:0; }
.infra-dialog small { color:var(--muted); }
.secret-input { position:relative; }
.secret-input button { position:absolute; right:.2rem; bottom:.65rem; }
.infra-dialog .secret-input input:not([type=checkbox]) { padding-right:3rem; }
.infra-dialog .dms-actions { flex:none; background:var(--paper); padding:.9rem 1.25rem; margin:0; border-top:1px solid var(--line); }
@media (max-width:480px) { .infra-columns { grid-template-columns:minmax(0,1fr); } }
</style>
