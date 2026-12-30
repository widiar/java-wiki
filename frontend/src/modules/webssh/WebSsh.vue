<script setup lang="ts">
import { computed, defineAsyncComponent, onMounted, onUnmounted, ref, watch } from 'vue'
import { House, Plus, X, Pencil, Trash2, SquareTerminal, KeyRound, FilePen } from '@lucide/vue'
import UnsavedChangesModal from '../../shared/UnsavedChangesModal.vue'
import Modal from '../../shared/Modal.vue'
import { api, message } from '../wiki/api'
import Terminal, { type Ready } from './Terminal.vue'
import Files from './Files.vue'
import SessionForm from './SessionForm.vue'
import { connectionPath, takePending, type OpenTarget, type SftpEntry, type SshSession } from './ssh'
// CodeMirror loads only when a file is opened.
const Editor = defineAsyncComponent(() => import('./Editor.vue'))

type Tab = { key: number; title: string; host: string; port: number; target: OpenTarget; info?: Ready; state: 'connecting' | 'connected' | 'closed'; attempt: number; ask?: SshSession }
const sessions = ref<SshSession[]>([])
const tabs = ref<Tab[]>([])
const active = ref<number>()
const editing = ref<SshSession | null>()
const removing = ref<SshSession>()
// Sessions without a saved password: asked before each connect and reconnect, dropped once connected.
const asking = ref<{ session: SshSession; tab?: Tab }>()
const typed = ref('')
const error = ref('')
let serial = 0
const clamp = (n: number) => Math.min(640, Math.max(240, n))
const width = ref(clamp(Number(localStorage.getItem('dms-ssh-sidebar-width')) || 305))
function resize(n: number) {
  width.value = clamp(n)
  localStorage.setItem('dms-ssh-sidebar-width', String(width.value))
}
function drag(event: PointerEvent) {
  const handle = event.currentTarget as HTMLElement
  if (handle.hasPointerCapture(event.pointerId)) resize(Math.round(event.clientX - handle.parentElement!.getBoundingClientRect().left))
}
const current = computed(() => tabs.value.find(t => t.key === active.value))
// Editor tabs sit next to terminal tabs; owner is the terminal tab whose connection opened the file.
type EditorTab = { key: number; owner: number; connection: string; path: string; name: string; dirty: boolean; saving: boolean }
const editors = ref<EditorTab[]>([])
const closing = ref<EditorTab>()
const currentEditor = computed(() => editors.value.find(e => e.key === active.value))
// The sidebar follows the terminal of the active editor tab.
const side = computed(() => currentEditor.value ? tabs.value.find(t => t.key === currentEditor.value?.owner) : current.value)
const unsaved = computed(() => editors.value.some(e => e.dirty || e.saving))
const emit = defineEmits<{ dirty: [value: boolean] }>()
watch(unsaved, value => emit('dirty', value))
function guard(event: BeforeUnloadEvent) {
  if (unsaved.value) event.preventDefault()
}
window.addEventListener('beforeunload', guard)
onUnmounted(() => window.removeEventListener('beforeunload', guard))

/** Opens a file in an editor tab, or focuses the tab that already has it open. */
function edit(owner: Tab, entry: SftpEntry) {
  const connection = owner.info!.id
  const open = editors.value.find(e => e.connection === connection && e.path === entry.path)
  if (open) { active.value = open.key; return }
  const tab = { key: ++serial, owner: owner.key, connection, path: entry.path, name: entry.name, dirty: false, saving: false }
  editors.value.push(tab)
  active.value = tab.key
}
/** Closes an editor tab (asks first if unsaved) and activates its left neighbour or its terminal. */
function closeEditor(tab: EditorTab, confirmed = false) {
  if ((tab.dirty || tab.saving) && !confirmed) { closing.value = tab; return }
  closing.value = undefined
  const index = editors.value.findIndex(e => e.key === tab.key)
  editors.value.splice(index, 1)
  if (active.value === tab.key) active.value = editors.value[Math.max(0, index - 1)]?.key ?? tab.owner
}
function patchEditor(tab: EditorTab, patch: Partial<EditorTab>) {
  Object.assign(editors.value.find(e => e.key === tab.key) ?? {}, patch)
}
function downloadFile(tab: EditorTab) {
  const link = document.createElement('a')
  link.href = '/api/' + connectionPath(tab.connection, 'download', tab.path)
  link.download = tab.name
  link.click()
}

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
/** Uses the typed password for a new tab, or to reconnect the tab that asked for it. */
function submitPassword() {
  const request = asking.value
  if (!request || !typed.value) return
  const target = { session: request.session.id, password: typed.value }
  asking.value = undefined
  typed.value = ''
  if (request.tab) update(request.tab, { target, state: 'connecting', attempt: request.tab.attempt + 1 })
  else open(request.session.name, request.session.host, request.session.port, target, request.session)
}
/**
 * A typed password for a saved session is dropped once connected; Reconnect asks again. Ad-hoc
 * targets from an Infrastructure card keep theirs, since there is nothing to ask against.
 */
function ready(tab: Tab, info: Ready) {
  const target = 'session' in tab.target ? { session: tab.target.session } : tab.target
  update(tab, { info, state: 'connected', target })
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
    <aside class="ssh-side" :style="{ '--ssh-side-width': width + 'px' }">
      <div role="separator" tabindex="0" class="resize-side" aria-orientation="vertical" aria-label="SSH sidebar width"
        :aria-valuenow="width" aria-valuemin="240" aria-valuemax="640"
        @keydown.left.prevent="resize(width - 16)" @keydown.right.prevent="resize(width + 16)"
        @pointerdown.prevent="($event.currentTarget as HTMLElement).setPointerCapture($event.pointerId)" @pointermove="drag" />
      <template v-for="tab in tabs" :key="tab.key">
        <Files v-if="tab.info" v-show="tab.key === side?.key" :connection="tab.info.id" :label="tab.title" :home="tab.info.home" @edit="edit(tab, $event)" />
      </template>
      <section v-if="!side?.info" aria-label="Sessions">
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
        <div v-for="tab in editors" :key="tab.key" class="tab" :class="{ current: tab.key === active }">
          <button :aria-current="tab.key === active ? 'page' : undefined" :title="tab.path" @click="active = tab.key">
            <FilePen :size="14" aria-hidden="true" />{{ tab.name }}<span v-if="tab.dirty" class="unsaved" aria-label="Unsaved changes">•</span>
          </button>
          <button :aria-label="'Close ' + tab.name" @click="closeEditor(tab)"><X :size="14" /></button>
        </div>
      </nav>
      <div class="body">
        <Terminal v-for="tab in tabs" v-show="tab.key === active" :key="tab.key + '-' + tab.attempt" :target="tab.target" :host="tab.host" :port="tab.port"
          :active="tab.key === active" :ask="!!tab.ask" @ask="ask(tab.ask!, tab)" @ready="ready(tab, $event)" @closed="update(tab, { info: undefined, state: 'closed' })" />
        <Editor v-for="tab in editors" v-show="tab.key === active" :key="tab.key" :connection="tab.connection" :path="tab.path"
          :name="tab.name" :active="tab.key === active" @dirty="patchEditor(tab, { dirty: $event })"
          @saving="patchEditor(tab, { saving: $event })" @download="downloadFile(tab); closeEditor(tab, true)" />
        <div v-if="active === undefined" class="welcome">
          <SquareTerminal :size="40" aria-hidden="true" />
          <h1>WebSSH</h1>
          <p>Select a saved session on the left to connect, or create a new one.</p>
          <button class="primary" @click="editing = null"><Plus :size="16" aria-hidden="true" />New session</button>
        </div>
      </div>
      <div class="status">
        <template v-if="currentEditor">
          <span :class="{ closed: currentEditor.dirty }">{{ currentEditor.saving ? 'Saving…' : currentEditor.dirty ? 'Unsaved changes' : 'No changes' }}</span>
          <span>{{ side?.title ?? 'Disconnected' }} · {{ currentEditor.path }}</span>
        </template>
        <template v-else-if="current">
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
    <UnsavedChangesModal v-if="closing" @stay="closing = undefined" @discard="closeEditor(closing, true)" />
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
.ssh-side { position: relative; box-sizing: border-box; padding: 0; display: flex; flex-direction: column; width: min(var(--ssh-side-width), 50vw); flex: none; border-right: 1px solid var(--line); background: var(--panel); min-height: 0; }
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
.unsaved { color: #e0b341; font-weight: 700; }
</style>
