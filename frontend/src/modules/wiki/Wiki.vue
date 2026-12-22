<script setup lang="ts">
import Users from '../identity/Users.vue'
import { ArrowUp, ArrowDown, FileText, FilePlus2, FolderInput, UsersRound, CalendarDays, CircleAlert, Database, Wrench, ChevronRight, Workflow, Trash2, SquareTerminal } from '@lucide/vue'
import Select from '../../shared/Select.vue'
import { computed, onMounted, onUnmounted, ref } from 'vue'
import UnsavedChangesModal from '../../shared/UnsavedChangesModal.vue'
import Modal from '../../shared/Modal.vue'
import Toast from '../../shared/Toast.vue'
import Exporter from '../exporter/Exporter.vue'
import WebSsh from '../webssh/WebSsh.vue'
import Calendar from "../calendar/Calendar.vue"
import Problems from '../problems/Problems.vue'
import GraphLibrary from '../cinematic-flow/GraphLibrary.vue'
const graphOpen = ref(false)
import Shell from '../platform/Shell.vue'
import Spaces from './Spaces.vue'
import Trash from './Trash.vue'
import Page from './Page.vue'
import Tree from './Tree.vue'
import IconDialog from './IconDialog.vue'
import { branch, canonicalHash, destinations, pageFromHash, pageHref, siblings, type IconTarget, type Item, type PageMove } from './tree'
import { api, message } from './api'

defineProps<{ username: string }>()
const emit = defineEmits<{ passwordChanged: []; logout: []; dirty: [value: boolean] }>()
const parent = ref<number | null>(null)
type Document = { id: number; title: string; content: string; author: string; modified: string; visibility?: 'PRIVATE' | 'PUBLIC' }
type Space = { id: number; name: string; slug: string; icon?: string | null }
const spaces = ref<Space[]>([])
const trashRevision = ref(0)
function renamedSpace(space: Space) {
  pages.value = pages.value.map(page => page.space === space.id ? { ...page, spaceSlug: space.slug } : page)
  activeHash = canonicalHash(pages.value, current.value?.id)
  trashRevision.value++
}
function removedSpace(id: number) {
  const active = pages.value.find(p => p.id === current.value?.id)
  pages.value = pages.value.filter(p => p.space !== id)
  if (active?.space === id) location.hash = 'trash'
  trashRevision.value++
}
async function restoredSpace() {
  notice.value = 'Space restored.'
  try {
    spaces.value = await api<Space[]>('spaces')
    await load(true)
  } catch (e) { error.value = message(e) }
}
const options = ref<Item>()
const target = ref<Item>()
const actionError = ref('')
const submitting = ref(false)
function newPage(space: number, childOf: number | null = null) {
  options.value = undefined
  title.value = ''
  parent.value = childOf
  actionError.value = ''
  creating.value = space
}
/** Opens the move or delete dialog; deleting the open page with unsaved changes asks first. */
function manage(item: Item, action: 'move' | 'delete') {
  options.value = undefined
  if (action === 'delete' && dirty.value && item.id === current.value?.id) {
    leave(() => {
      markDirty(false)
      draftKey.value++
      manage(item, action)
    })
    return
  }
  target.value = item
  destinationSpace.value = item.space
  destination.value = null
  actionError.value = ''
  moving.value = action === 'move'
  removing.value = action === 'delete'
}
function manageCurrent(action: 'move' | 'delete') {
  const item = pages.value.find(p => p.id === current.value?.id)
  if (item) manage(item, action)
}
const pages = ref<Item[]>([])
const current = ref<Document>()
const error = ref('')
const creating = ref<number>()
const title = ref('')
const moving = ref(false)
const destinationSpace = ref<number>()
const peers = computed(() => options.value ? siblings(pages.value, options.value) : [])
const destination = ref<number | null>(null)
const calendar = ref(false)
const problems = ref(false)
const exporting = ref(false)
const sshOpen = ref(false)
const managingUsers = ref(false)
const trash = ref(false)
const draftKey = ref(0)
const dirty = ref(false)
let loading: AbortController | undefined
let activeHash = location.hash

function markDirty(value: boolean) {
  dirty.value = value
  emit('dirty', value)
}

const pending = ref<() => void>()
/** Runs `action` now, or after the user confirms leaving unsaved changes. */
function leave(action: () => void) {
  if (dirty.value) pending.value = action
  else action()
}
function discard() {
  const action = pending.value
  pending.value = undefined
  action?.()
}
function logout() {
  leave(() => emit('logout'))
}
/**
 * hashchange handler. With unsaved changes the old hash is put back until the user confirms;
 * then the new hash is applied and the view reloads.
 */
function navigate() {
  const target = location.hash
  if (target === activeHash) return
  if (dirty.value) history.replaceState(null, '', location.pathname + location.search + activeHash)
  leave(() => {
    activeHash = target
    history.replaceState(null, '', location.pathname + location.search + target)
    markDirty(false)
    current.value = undefined
    load()
  })
}

/** After a save: update the sidebar, and reload it on a rename so slugs and the URL follow. */
async function saved(page: Document) {
  markDirty(false)
  const renamed = current.value?.title !== page.title
  current.value = page
  const entry = pages.value.find(item => item.id === page.id)
  if (entry) entry.title = page.title
  if (!renamed || page.id === 0) return
  try {
    pages.value = await api<Item[]>('pages')
    activeHash = canonicalHash(pages.value, page.id)
  } catch (e) { error.value = message(e) }
}

function selectPage(id: number) {
  location.hash = 'page-' + id
}

const notice = ref('')
const removing = ref(false)
const deleting = ref(false)
async function remove() {
  if (!target.value || deleting.value || !removing.value) return
  deleting.value = true
  try {
    await api('pages/' + target.value.id, 'DELETE')
    notice.value = 'Page moved to Trash.'
    removing.value = false
    const id = target.value.id
    // load() reuses the cached tree, so drop the page here even when leaving for Trash.
    pages.value = pages.value.filter(p => p.id !== id)
    if (current.value?.id === id) location.hash = 'trash'
  } catch (e) {
    actionError.value = pages.value.some(p => p.parent === target.value?.id)
      ? 'Move or delete child pages first.' : message(e)
  } finally { deleting.value = false }
}

const iconTarget = ref<IconTarget>()
async function setIcon(icon: string | null) {
  const target = iconTarget.value
  if (!target || submitting.value) return
  submitting.value = true
  actionError.value = ''
  try {
    await api(`${target.kind}/${target.id}/icon`, 'PUT', { icon })
    const row = (target.kind === 'spaces' ? spaces.value : pages.value).find(item => item.id === target.id)
    if (row) row.icon = icon
    iconTarget.value = undefined
  } catch (e) { actionError.value = message(e) }
  finally { submitting.value = false }
}

async function reorderSpace(id: number, before: number | null) {
  if (submitting.value) return
  submitting.value = true
  try {
    await api('spaces/' + id + '/move', 'POST', { before })
    spaces.value = await api<Space[]>('spaces')
  } catch (e) { notice.value = message(e) }
  finally { submitting.value = false }
}

/** Moves a page one place up (step -1) or down (+1) among its siblings. */
function shiftPage(item: Item, step: number) {
  const index = peers.value.findIndex(p => p.id === item.id)
  if (!peers.value[index + step]) return
  const before = peers.value[step < 0 ? index - 1 : index + 2]?.id ?? null
  options.value = undefined
  movePage({ id: item.id, space: item.space, parent: item.parent, before })
}

async function movePage({ id, ...position }: PageMove) {
  if (submitting.value) return
  submitting.value = true
  actionError.value = ''
  try {
    await api('pages/' + id + '/move', 'POST', position)
    pages.value = await api<Item[]>('pages')
    activeHash = canonicalHash(pages.value, current.value?.id)
    moving.value = false
    trashRevision.value++
  } catch (e) {
    if (moving.value) actionError.value = message(e)
    else notice.value = message(e)
  } finally { submitting.value = false }
}

function move() {
  if (!target.value || destinationSpace.value === undefined) return
  movePage({ id: target.value.id, space: destinationSpace.value, parent: destination.value, before: null })
}

/**
 * Shows the view named by the hash (calendar, users, exporter, ssh, trash) or loads the page it
 * points to. A newer load aborts the older one's requests.
 *
 * The sidebar tree is reused between navigations. It is fetched again on the first load, with
 * `refresh`, or when the target page is missing from it (created, restored or renamed elsewhere).
 * Changes made by other admins show up only then or after a reload.
 */
async function load(refresh = false) {
  removing.value = false
  options.value = undefined
  creating.value = undefined
  calendar.value = location.hash === "#calendar"
  problems.value = location.hash === "#problems"
  managingUsers.value = location.hash === "#users"
  exporting.value = location.hash === "#database-exporter"
  sshOpen.value = location.hash === '#ssh'
  trash.value = location.hash === '#trash'
  moving.value = false
  loading?.abort()
  const { signal } = loading = new AbortController()
  error.value = ''
  try {
    const tree = () => api<Item[]>('pages', 'GET', undefined, signal)
    const fresh = refresh || !pages.value.length
    let items = fresh ? await tree() : pages.value
    const id = await pageFromHash(location.hash, items, query => api<number>('pages/resolve?' + query, 'GET', undefined, signal))
    // Home (id 0) lives outside the tree.
    if (id && !fresh && !items.some(item => item.id === id)) items = await tree()
    const page = id !== undefined ? await api<Document>('pages/' + id, 'GET', undefined, signal) : undefined
    if (signal.aborted) return
    pages.value = items
    current.value = page
    activeHash = canonicalHash(items, page?.id)
  } catch (e) {
    if (!signal.aborted) error.value = message(e)
  }
}

async function create(space: number) {
  if (submitting.value || !title.value.trim()) return
  submitting.value = true
  try {
    const id = await api<number>('pages', 'POST', { space, title: title.value, parent: parent.value })
    parent.value = null
    creating.value = undefined
    title.value = ''
    location.hash = 'page-' + id
  } catch (e) { actionError.value = message(e) }
  finally { submitting.value = false }
}

onMounted(() => {
  load()
  window.addEventListener('hashchange', navigate)
})
onUnmounted(() => {
  loading?.abort()
  window.removeEventListener('hashchange', navigate)
})
</script>

<template>
  <Shell @password-changed="$emit('passwordChanged')" :dirty="dirty" :pages="pages" :spaces="spaces" :active="current?.id" :username="username" @logout="logout">
    <template #sidebar>
      <Spaces v-model="spaces" @reorder="reorderSpace" v-slot="{ manageSpace }" @notice="notice = $event"
        :draft-space="dirty ? pages.find(p => p.id === current?.id)?.space : undefined"
        @renamed="renamedSpace" @removed="removedSpace">
        <Tree :pages="pages" :spaces="spaces" :active="current?.id" :username="username"
          @reorder="reorderSpace" @move="movePage" @add="newPage" @space-actions="manageSpace" @actions="options = $event"
          @icon="actionError = ''; iconTarget = $event" />
      </Spaces>
    </template>
    <template #utilities>
      <nav class="utilities" aria-label="Workspace actions">
        <a href="#calendar" :aria-current="calendar ? 'page' : undefined"><CalendarDays :size="16" aria-hidden="true" />Calendar</a>
        <a href="#problems" :aria-current="problems ? 'page' : undefined"><CircleAlert :size="16" aria-hidden="true" />Handling Problem</a>
        <details :open="exporting || sshOpen">
          <summary><Wrench :size="16" aria-hidden="true" />Tools<ChevronRight :size="14" aria-hidden="true" /></summary>
          <button @click="graphOpen = true"><Workflow :size="15" aria-hidden="true" />Cinematic Flow</button>
          <a href="#database-exporter" :aria-current="exporting ? 'page' : undefined"><Database :size="15" aria-hidden="true"/>Database Exporter</a>
          <a href="#ssh" :aria-current="sshOpen ? 'page' : undefined"><SquareTerminal :size="15" aria-hidden="true"/>WebSSH</a>
        </details>
      </nav>
    </template>
    <template #admin>
      <a href="#users" :aria-current="managingUsers ? 'page' : undefined"><UsersRound :size="16" aria-hidden="true"/>Users</a>
      <a href="#trash" :aria-current="trash ? 'page' : undefined"><Trash2 :size="16" aria-hidden="true" />Trash</a>
    </template>
    <template #breadcrumb><a href="#">Home</a>
      <template v-if="calendar"> / Calendar</template>
      <template v-if="problems"> / Handling Problem</template>
      <template v-if="managingUsers"> / Users</template>
      <template v-if="trash"> / Trash</template>
      <template v-if="exporting"> / Database Exporter</template>
      <template v-if="sshOpen"> / WebSSH</template>
      <template v-for="p in branch(pages, current?.id ?? 0)" :key="p.id">
        / <a :href="pageHref(p)">{{ p.title }}</a>
      </template>
    </template>
    <slot />
    <GraphLibrary v-if="graphOpen" @close="graphOpen = false" @saved="graphOpen = false; notice = 'Graph saved.'" />
    <Toast :text="notice" @clear="notice = ''" />
    <Modal v-if="options" :icon="FileText" :title="options.title" @cancel="options = undefined">
      <button @click="newPage(options.space, options.id)"><FilePlus2 :size="16" aria-hidden="true" />New child page</button>
      <button @click="manage(options, 'move')"><FolderInput :size="16" aria-hidden="true" />Move</button>
      <button :disabled="peers[0]?.id === options.id" @click="shiftPage(options, -1)"><ArrowUp :size="16" aria-hidden="true" />Move up</button>
      <button :disabled="peers.at(-1)?.id === options.id" @click="shiftPage(options, 1)"><ArrowDown :size="16" aria-hidden="true" />Move down</button>
      <button @click="manage(options, 'delete')"><Trash2 :size="16" aria-hidden="true" />Delete</button>
      <div class="dms-actions"><button @click="options = undefined">Cancel</button></div>
    </Modal>
    <Modal v-if="creating !== undefined" :icon="FilePlus2" title="New page" :busy="submitting" @cancel="creating = undefined">
      <form @submit.prevent="create(creating)">
        <input v-model="title" autofocus placeholder="Page title" aria-label="Page title" required maxlength="240" />
        <Select v-model="parent" label="Parent page" :options="[{ value: null, label: 'No parent' }, ...pages.filter(p => p.space === creating).map(p => ({ value: p.id, label: p.title }))]" />
        <p v-if="actionError" role="alert">{{ actionError }}</p>
        <div class="dms-actions">
          <button type="button" :disabled="submitting" @click="creating = undefined">Cancel</button>
          <button type="submit" :disabled="submitting || !title.trim()"><FilePlus2 :size="16" aria-hidden="true" />Create page</button>
        </div>
      </form>
    </Modal>
    <Modal v-if="removing" :icon="Trash2" title="Move page to Trash?" :busy="deleting" @cancel="removing = false">
      <p>{{ target?.title }}</p>
      <p v-if="actionError" role="alert">{{ actionError }}</p>
      <div class="dms-actions">
        <button autofocus :disabled="deleting" @click="removing = false">Cancel</button>
        <button class="primary" :disabled="deleting" @click="remove"><Trash2 :size="16" aria-hidden="true" />Move to Trash</button>
      </div>
    </Modal>
    <Modal v-if="moving && target" :icon="FolderInput" title="Move page" :busy="submitting" @cancel="moving = false">
      <form class="move-page" @submit.prevent="move">
        <p>Move “{{ target.title }}” and its subpages to the end of the selected destination.</p>
        <strong>Space</strong>
        <Select v-model="destinationSpace" label="Space" @update:model-value="destination = null"
          :options="spaces.map(s => ({ value: s.id, label: s.name }))" />
        <p v-if="actionError" role="alert">{{ actionError }}</p>
        <strong>Parent page</strong>
        <Select v-model="destination" label="Destination" :options="[{ value: null, label: 'Space root' }, ...destinations(pages, target.id, destinationSpace).map(p => ({ value: p.id, label: p.title }))]" />
        <div class="dms-actions">
          <button type="button" :disabled="submitting" @click="moving = false">Cancel</button>
          <button class="primary" type="submit" :disabled="submitting"><FolderInput :size="16" aria-hidden="true" />Move here</button>
        </div>
      </form>
    </Modal>
    <IconDialog v-if="iconTarget" :name="iconTarget.name" :icon="iconTarget.icon" :busy="submitting" :error="actionError"
      @pick="setIcon" @close="iconTarget = undefined" />
    <UnsavedChangesModal v-if="pending" @stay="pending = undefined" @discard="discard" />
    <p v-if="error" role="alert">{{ error }}</p>
    <Users v-if="managingUsers" :username="username"/>
    <Exporter v-else-if="exporting" member />
    <WebSsh v-else-if="sshOpen" @dirty="markDirty" />
    <Calendar v-else-if="calendar" :key="username" :username="username" editable />
    <Problems v-else-if="problems" @dirty="markDirty" />
    <Trash v-else-if="trash" :key="trashRevision" @space-restored="restoredSpace"
      @space-purged="notice = 'Space permanently deleted.'" @restored="notice = 'Page restored.'; selectPage($event)" @purged="notice = 'Page permanently deleted.'" />
    <template v-else-if="current">
      <Page :key="current.id + current.modified + draftKey" @dirty="markDirty" :page="current" @saved="saved"
        @move="manageCurrent('move')" @delete="manageCurrent('delete')" />
    </template>
    <template v-else>
      <h1>Welcome, {{ username }}</h1>
      <p>Select a page or create a space to start writing.</p>
    </template>
  </Shell>
</template>

<style>
.workspace form.move-page { display: grid; grid-template-columns: minmax(0, 1fr); gap: .6rem; }
.move-page p { margin: 0 0 .5rem; }
.move-page strong { font-size: .85rem; }
.workspace a { color: var(--accent); overflow-wrap: anywhere; }
.workspace header nav { overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.utilities { margin-top: auto; padding-block: .5rem; border-top: 1px solid var(--line); }
.workspace .utilities :is(summary,button,a) { display: flex; align-items: center; gap: .6rem; width: 100%; padding: .45rem .55rem; font-size: .875rem; color: var(--muted); text-decoration: none; border-radius: .5rem; cursor: pointer; }
.workspace .utilities :is(summary:hover,button:hover,a:hover,[aria-current]) { background: var(--tint); color: var(--accent); }
.utilities summary svg:last-child { margin-left: auto; }
.utilities details[open] summary svg:last-child { transform: rotate(90deg); }
.workspace .utilities details :is(button,a) { padding-left: 1.55rem; }
</style>
