<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { House, Plus, X, Pencil, Trash2, SquareTerminal, KeyRound } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import { api, message } from '../wiki/api'
import Terminal, { type Ready } from './Terminal.vue'
import Files from './Files.vue'
import SessionForm from './SessionForm.vue'
import { takePending, type OpenTarget, type SshSession } from './ssh'

type Tab = { key: number; title: string; host: string; port: number; target: OpenTarget; info?: Ready; state: 'connecting' | 'connected' | 'closed'; attempt: number; ask?: SshSession }
const sessions = ref<SshSession[]>([])
const tabs = ref<Tab[]>([])
const active = ref<number>()
const editing = ref<SshSession | null>()
const removing = ref<SshSession>()
// Sessions without a saved password: asked before each connect and reconnect, kept only in the tab.
const asking = ref<{ session: SshSession; tab?: Tab }>()
const typed = ref('')
const error = ref('')
let serial = 0
const current = computed(() => tabs.value.find(t => t.key === active.value))

async function load() {
  try { sessions.value = await api<SshSession[]>('ssh/sessions') }
  catch (e) { error.value = message(e) }
}
function open(title: string, host: string, port: number, target: OpenTarget, ask?: SshSession) {
  const tab: Tab = { key: ++serial, title, host, port, target, state: 'connecting', attempt: 0, ask }
  tabs.value.push(tab)
  active.value = tab.key
}
function connect(s: SshSession) {
  if (s.savedPassword) open(s.name, s.host, s.port, { session: s.id })
  else ask(s)
}
function ask(session: SshSession, tab?: Tab) {
  typed.value = ''
  asking.value = { session, tab }
}
function submitPassword() {
  const request = asking.value
  if (!request || !typed.value) return
  const target = { session: request.session.id, password: typed.value }
  asking.value = undefined
  typed.value = ''
  if (request.tab) update(request.tab, { target, state: 'connecting', attempt: request.tab.attempt + 1 })
  else open(request.session.name, request.session.host, request.session.port, target, request.session)
}
function close(tab: Tab) {
  const index = tabs.value.indexOf(tab)
  tabs.value.splice(index, 1)
  if (active.value === tab.key) active.value = tabs.value[Math.max(0, index - 1)]?.key
}
function update(tab: Tab, patch: Partial<Tab>) {
  Object.assign(tabs.value.find(t => t.key === tab.key) ?? {}, patch)
}
async function remove() {
  const target = removing.value
  if (!target) return
  try {
    await api('ssh/sessions/' + target.id, 'DELETE')
    removing.value = undefined
    await load()
  } catch (e) { error.value = message(e); removing.value = undefined }
}

onMounted(() => {
  load()
  const pending = takePending()
  if (pending && 'host' in pending) open(pending.label, pending.host, pending.port, pending)
})
</script>

<template>
  <div class="webssh">
    <aside class="ssh-side">
      <template v-for="tab in tabs" :key="tab.key">
        <Files v-if="tab.info" v-show="tab.key === active" :connection="tab.info.id" :label="tab.title" :home="tab.info.home" />
      </template>
      <section v-if="!current?.info" aria-label="Sessions">
        <div class="side-head">
          <small>SESSIONS</small>
          <button aria-label="New session" title="New session" @click="editing = null"><Plus :size="16" /></button>
        </div>
        <p v-if="error" role="alert" class="error">{{ error }}</p>
        <ul class="sessions">
          <li v-for="s in sessions" :key="s.id">
            <button class="session" :title="s.username + '@' + s.host + ':' + s.port" @click="connect(s)">
              <span class="dot" :class="{ on: tabs.some(t => 'session' in t.target && t.target.session === s.id && t.state === 'connected') }" />
              <span>{{ s.name }}</span>
            </button>
            <button :aria-label="'Edit ' + s.name" title="Edit" @click="editing = s"><Pencil :size="14" /></button>
            <button :aria-label="'Delete ' + s.name" title="Delete" @click="removing = s"><Trash2 :size="14" /></button>
          </li>
          <li v-if="!sessions.length" class="empty">No saved sessions yet.</li>
        </ul>
      </section>
    </aside>
    <section class="ssh-main">
      <nav class="tabs" aria-label="SSH tabs">
        <button class="home-tab" :aria-current="active === undefined ? 'page' : undefined" aria-label="Home" title="Home" @click="active = undefined"><House :size="16" /></button>
        <div v-for="tab in tabs" :key="tab.key" class="tab" :class="{ current: tab.key === active }">
          <button :aria-current="tab.key === active ? 'page' : undefined" @click="active = tab.key">
            <span class="dot" :class="tab.state" />{{ tab.title }}
          </button>
          <button :aria-label="'Close ' + tab.title" @click="close(tab)"><X :size="14" /></button>
        </div>
      </nav>
      <div class="body">
        <Terminal v-for="tab in tabs" v-show="tab.key === active" :key="tab.key + '-' + tab.attempt" :target="tab.target" :host="tab.host" :port="tab.port"
          :active="tab.key === active" :ask="!!tab.ask" @ask="ask(tab.ask!, tab)" @ready="update(tab, { info: $event, state: 'connected' })" @closed="update(tab, { info: undefined, state: 'closed' })" />
        <div v-if="active === undefined" class="welcome">
          <SquareTerminal :size="40" aria-hidden="true" />
          <h1>WebSSH</h1>
          <p>Select a saved session on the left to connect, or create a new one.</p>
          <button class="primary" @click="editing = null"><Plus :size="16" aria-hidden="true" />New session</button>
        </div>
      </div>
      <div class="status">
        <template v-if="current">
          <span :class="current.state">{{ current.state === 'connected' ? 'Connected' : current.state === 'connecting' ? 'Connecting…' : 'Disconnected' }}</span>
          <span>{{ current.title }} · {{ current.host }}:{{ current.port }}</span>
          <span>SSH · UTF-8</span>
        </template>
        <span v-else>Home</span>
        <span class="count">{{ tabs.length }} session{{ tabs.length === 1 ? '' : 's' }} open</span>
      </div>
    </section>
    <SessionForm v-if="editing !== undefined" :session="editing ?? undefined" @cancel="editing = undefined" @saved="editing = undefined; load()" />
    <Modal v-if="asking" :icon="KeyRound" :title="'ssh ' + asking.session.username + '@' + asking.session.host" @cancel="asking = undefined">
      <form class="ssh-password" @submit.prevent="submitPassword">
        <label>Password<input v-model="typed" type="password" autofocus required autocomplete="off" /></label>
        <div class="dms-actions">
          <button type="button" @click="asking = undefined">Cancel</button>
          <button class="primary" type="submit" :disabled="!typed">Connect</button>
        </div>
      </form>
    </Modal>
    <Modal v-if="removing" :icon="Trash2" title="Delete session?" @cancel="removing = undefined">
      <p>{{ removing.name }} ({{ removing.username }}@{{ removing.host }}). Open tabs stay connected.</p>
      <div class="dms-actions">
        <button autofocus @click="removing = undefined">Cancel</button>
        <button class="primary" @click="remove"><Trash2 :size="16" aria-hidden="true" />Delete</button>
      </div>
    </Modal>
  </div>
</template>

<style>
.workspace main:has(> .webssh) { width: 100%; padding: 0; }
</style>
<style scoped>
.webssh { display: flex; height: calc(100dvh - 4rem); min-height: 24rem; overflow: hidden; }
.workspace form.ssh-password { display: grid; grid-template-columns: minmax(0, 1fr); }
.ssh-password label { font-size: .85rem; color: var(--muted); }
.ssh-side { display: flex; flex-direction: column; width: 17rem; flex: none; border-right: 1px solid var(--line); background: var(--panel); min-height: 0; }
.side-head { display: flex; align-items: center; justify-content: space-between; padding: .8rem .8rem .4rem; }
.side-head small { color: var(--muted); letter-spacing: .06em; }
.sessions { list-style: none; margin: 0; padding: .3rem .5rem; overflow: auto; }
.sessions li { display: flex; align-items: center; gap: .1rem; }
.workspace .session { flex: 1; min-width: 0; display: flex; align-items: center; gap: .6rem; text-align: left; }
.session span:last-child { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.sessions li > button:not(.session) { opacity: 0; }
.sessions li:hover > button, .sessions li:focus-within > button { opacity: 1; }
.empty, .error { padding: .5rem .8rem; color: var(--muted); font-size: .85rem; }
.error { color: #c43c3c; }
.dot { flex: none; width: .5rem; height: .5rem; border-radius: 50%; background: #7b8697; }
.dot.on, .dot.connected { background: #3fbf8f; }
.dot.connecting { background: #e0b341; }
.ssh-main { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.tabs { display: flex; align-items: end; gap: .2rem; padding: .4rem .5rem 0; border-bottom: 1px solid var(--line); overflow-x: auto; }
.tab { display: flex; align-items: center; border-radius: .5rem .5rem 0 0; border-top: 2px solid transparent; }
.tab.current { background: var(--tint); border-top-color: #3fbf8f; }
.workspace .tab button { display: flex; align-items: center; gap: .45rem; white-space: nowrap; border-radius: .5rem .5rem 0 0; }
.workspace .home-tab[aria-current] { background: var(--tint); color: var(--accent); }
.body { flex: 1; min-height: 0; display: flex; position: relative; }
.welcome { flex: 1; display: grid; place-content: center; justify-items: center; gap: .3rem; text-align: center; color: var(--muted); }
.welcome h1 { color: var(--ink); margin: .2rem 0 0; }
.status { display: flex; gap: 1.2rem; align-items: center; min-height: 2rem; padding: 0 1rem;
  font-size: .8rem; color: var(--muted); border-top: 1px solid var(--line); }
.status .connected { color: #2f9e75; }
.status .closed { color: #c43c3c; }
.status .count { margin-left: auto; }
</style>
