<script setup lang="ts">
import Users from '../identity/Users.vue'
import { UsersRound, CalendarDays, Database, Wrench, ChevronRight, Workflow, Trash2 } from '@lucide/vue'
import Select from '../../shared/Select.vue'
import { onMounted, onUnmounted, ref } from 'vue'
import UnsavedChangesModal from '../../shared/UnsavedChangesModal.vue'
import Modal from '../../shared/Modal.vue'
import Toast from '../../shared/Toast.vue'
import Exporter from '../exporter/Exporter.vue'
import Calendar from "../calendar/Calendar.vue"
import GraphLibrary from '../cinematic-flow/GraphLibrary.vue'
const graphOpen = ref(false)
import Shell from '../platform/Shell.vue'
import Spaces from './Spaces.vue'
import Trash from './Trash.vue'
import Page from './Page.vue'
import Tree from './Tree.vue'
import { branch, canonicalHash, destinations, pageFromHash, pageHref, type Item } from './tree'
import { api, message } from './api'

defineProps<{ username: string }>()
const emit = defineEmits<{ passwordChanged: []; logout: []; dirty: [value: boolean] }>()
const parent = ref<number | null>(null)
type Document = { id: number; title: string; content: string; author: string; modified: string; visibility?: 'PRIVATE' | 'PUBLIC' }
type Space = { id: number; name: string; slug: string }
const spaces = ref<Space[]>([])
const trashRevision = ref(0)
function renamedSpace(space: Space) {
  for (const page of pages.value) {
    if (page.space === space.id) page.spaceSlug = space.slug
  }
  activeHash = canonicalHash(pages.value, current.value?.id)
  trashRevision.value++
}
function removedSpace(id: number) {
  const active = pages.value.find(p => p.id === current.value?.id)
  pages.value = pages.value.filter(p => p.space !== id)
  if (active?.space === id) location.hash = 'trash'
  trashRevision.value++
}
function restoredSpace(space: Space) {
  spaces.value = [...spaces.value, space]
  notice.value = 'Space restored.'
  load()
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
function manage(item: Item, action: 'move' | 'delete') {
  options.value = undefined
  if (dirty.value && item.id === current.value?.id) {
    leave(() => {
      markDirty(false)
      draftKey.value++
      manage(item, action)
    })
    return
  }
  target.value = item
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
const destination = ref<number | null>(null)
const calendar = ref(false)
const exporting = ref(false)
const managingUsers = ref(false)
const trash = ref(false)
const draftKey = ref(0)
const dirty = ref(false)
let request = 0
let activeHash = location.hash

function markDirty(value: boolean) {
  dirty.value = value
  emit('dirty', value)
}

const pending = ref<() => void>()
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
    if (current.value?.id === target.value.id) location.hash = 'trash'
    else pages.value = pages.value.filter(p => p.id !== target.value?.id)
  } catch (e) {
    actionError.value = pages.value.some(p => p.parent === target.value?.id)
      ? 'Move or delete child pages first.' : message(e)
  } finally { deleting.value = false }
}

async function move() {
  const item = target.value
  if (!item || submitting.value) return
  submitting.value = true
  try {
    await api('pages/' + item.id + '/move', 'POST', { parent: destination.value })
    if (current.value?.id === item.id) await load()
    else pages.value = await api<Item[]>('pages')
    moving.value = false
  } catch (e) { actionError.value = message(e) }
  finally { submitting.value = false }
}

async function load() {
  removing.value = false
  options.value = undefined
  creating.value = undefined
  calendar.value = location.hash === "#calendar"
  managingUsers.value = location.hash === "#users"
  exporting.value = location.hash === "#database-exporter"
  trash.value = location.hash === '#trash'
  moving.value = false
  const serial = ++request
  error.value = ''
  try {
    const items = await api<Item[]>('pages')
    const id = await pageFromHash(location.hash, items, query => api<number>('pages/resolve?' + query))
    const page = id !== undefined ? await api<Document>('pages/' + id) : undefined
    if (serial !== request) return
    pages.value = items
    current.value = page
    activeHash = canonicalHash(items, page?.id)
  } catch (e) {
    if (serial === request) error.value = message(e)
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
onUnmounted(() => window.removeEventListener('hashchange', navigate))
</script>

<template>
  <Shell @password-changed="$emit('passwordChanged')" :dirty="dirty" :pages="pages" :spaces="spaces" :active="current?.id" :username="username" @logout="logout">
    <template #sidebar>
      <Spaces v-model="spaces" v-slot="{ manageSpace }" @notice="notice = $event"
        :draft-space="dirty ? pages.find(p => p.id === current?.id)?.space : undefined"
        @renamed="renamedSpace" @removed="removedSpace">
        <Tree :pages="pages" :spaces="spaces" :active="current?.id" :username="username"
          @add="newPage" @space-actions="manageSpace" @actions="options = $event" />
      </Spaces>
    </template>
    <template #utilities>
      <nav class="utilities" aria-label="Workspace actions">
        <a href="#calendar" :aria-current="calendar ? 'page' : undefined"><CalendarDays :size="16" aria-hidden="true" />Calendar</a>
        <details :open="exporting">
          <summary><Wrench :size="16" aria-hidden="true" />Tools<ChevronRight :size="14" aria-hidden="true" /></summary>
          <button @click="graphOpen = true"><Workflow :size="15" aria-hidden="true" />Cinematic Flow</button>
          <a href="#database-exporter" :aria-current="exporting ? 'page' : undefined"><Database :size="15" aria-hidden="true"/>Database Exporter</a>
        </details>
        <a href="#users" :aria-current="managingUsers ? 'page' : undefined"><UsersRound :size="16" aria-hidden="true"/>Users</a>
        <a href="#trash" :aria-current="trash ? 'page' : undefined"><Trash2 :size="16" aria-hidden="true" />Trash</a>
      </nav>
    </template>
    <template #breadcrumb><a href="#">Home</a>
      <template v-if="calendar"> / Calendar</template>
      <template v-if="managingUsers"> / Users</template>
      <template v-if="exporting"> / Database Exporter</template>
      <template v-for="p in branch(pages, current?.id ?? 0)" :key="p.id">
        / <a :href="pageHref(p)">{{ p.title }}</a>
      </template>
    </template>
    <slot />
    <GraphLibrary v-if="graphOpen" @close="graphOpen = false" @saved="graphOpen = false; notice = 'Graph saved.'" />
    <Toast :text="notice" @clear="notice = ''" />
    <Modal v-if="options" :title="options.title" @cancel="options = undefined">
      <button @click="newPage(options.space, options.id)">New child page</button>
      <button @click="manage(options, 'move')">Move</button>
      <button @click="manage(options, 'delete')">Delete</button>
      <div class="dms-actions"><button @click="options = undefined">Cancel</button></div>
    </Modal>
    <Modal v-if="creating !== undefined" title="New page" :busy="submitting" @cancel="creating = undefined">
      <form @submit.prevent="create(creating)">
        <input v-model="title" autofocus placeholder="Page title" aria-label="Page title" required maxlength="240" />
        <Select v-model="parent" label="Parent page" :options="[{ value: null, label: 'No parent' }, ...pages.filter(p => p.space === creating).map(p => ({ value: p.id, label: p.title }))]" />
        <p v-if="actionError" role="alert">{{ actionError }}</p>
        <div class="dms-actions">
          <button type="button" :disabled="submitting" @click="creating = undefined">Cancel</button>
          <button type="submit" :disabled="submitting || !title.trim()">Create page</button>
        </div>
      </form>
    </Modal>
    <Modal v-if="removing" title="Move page to Trash?" :busy="deleting" @cancel="removing = false">
      <p>{{ target?.title }}</p>
      <p v-if="actionError" role="alert">{{ actionError }}</p>
      <div class="dms-actions">
        <button autofocus :disabled="deleting" @click="removing = false">Cancel</button>
        <button class="primary" :disabled="deleting" @click="remove">Move to Trash</button>
      </div>
    </Modal>
    <Modal v-if="moving && target" title="Move page" :busy="submitting" @cancel="moving = false">
      <form @submit.prevent="move">
        <p>{{ target.title }}</p>
        <p v-if="actionError" role="alert">{{ actionError }}</p>
        <Select v-model="destination" label="Destination" :options="[{ value: null, label: 'Space root' }, ...destinations(pages, target.id).map(p => ({ value: p.id, label: p.title }))]" />
        <div class="dms-actions">
          <button type="button" :disabled="submitting" @click="moving = false">Cancel</button>
          <button class="primary" type="submit" :disabled="submitting">Move here</button>
        </div>
      </form>
    </Modal>
    <UnsavedChangesModal v-if="pending" @stay="pending = undefined" @discard="discard" />
    <p v-if="error" role="alert">{{ error }}</p>
    <Users v-if="managingUsers" :username="username"/>
    <Exporter v-else-if="exporting" member />
    <Calendar v-else-if="calendar" :key="username" :username="username" editable />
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
.workspace a { color: var(--accent); overflow-wrap: anywhere; }
.workspace header nav { overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.utilities { margin-top: auto; padding-block: .5rem; border-top: 1px solid var(--line); }
.workspace .utilities + footer { margin-top: 0; }
.workspace .utilities :is(summary,button,a) { display: flex; align-items: center; gap: .6rem; width: 100%; padding: .45rem .55rem; font-size: .875rem; color: var(--muted); text-decoration: none; border-radius: .5rem; cursor: pointer; }
.workspace .utilities :is(summary:hover,button:hover,a:hover,[aria-current]) { background: var(--tint); color: var(--accent); }
.utilities summary svg:last-child { margin-left: auto; }
.utilities details[open] summary svg:last-child { transform: rotate(90deg); }
.workspace .utilities details :is(button,a) { padding-left: 1.55rem; }
</style>
