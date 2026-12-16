<script setup lang="ts">
import Select from '../../shared/Select.vue'
import { onMounted, onUnmounted, ref } from 'vue'
import UnsavedChangesModal from '../../shared/UnsavedChangesModal.vue'
import Modal from '../../shared/Modal.vue'
import Toast from '../../shared/Toast.vue'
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
const emit = defineEmits<{ logout: []; dirty: [value: boolean] }>()
const parent = ref<number | null>(null)
type Document = { id: number; title: string; content: string; author: string; modified: string; visibility?: 'PRIVATE' | 'PUBLIC' }
const pages = ref<Item[]>([])
const current = ref<Document>()
const error = ref('')
const creating = ref<number>()
const title = ref('')
const moving = ref(false)
const destination = ref<number | null>(null)
const trash = ref(false)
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
  if (!renamed) return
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
  if (!current.value || deleting.value || !removing.value) return
  deleting.value = true
  try {
    await api('pages/' + current.value.id, 'DELETE')
    notice.value = 'Page moved to Trash.'
    location.hash = 'trash'
  } catch (e) {
    error.value = pages.value.some(p => p.parent === current.value?.id)
      ? 'Move or delete child pages first.' : message(e)
  } finally { deleting.value = false; removing.value = false }
}

async function move() {
  try {
    await api('pages/' + current.value?.id + '/move', 'POST', { parent: destination.value })
    await load()
  } catch (e) { error.value = message(e) }
}

async function load() {
  removing.value = false
  trash.value = location.hash === '#trash'
  moving.value = false
  const serial = ++request
  error.value = ''
  try {
    const items = await api<Item[]>('pages')
    const id = await pageFromHash(location.hash, items, query => api<number>('pages/resolve?' + query))
    const page = id ? await api<Document>('pages/' + id) : undefined
    if (serial !== request) return
    pages.value = items
    current.value = page
    activeHash = canonicalHash(items, page?.id)
  } catch (e) {
    if (serial === request) error.value = message(e)
  }
}

async function create(space: number) {
  try {
    const id = await api<number>('pages', 'POST', { space, title: title.value, parent: parent.value })
    parent.value = null
    creating.value = undefined
    title.value = ''
    location.hash = 'page-' + id
  } catch (e) { error.value = message(e) }
}

onMounted(() => {
  load()
  window.addEventListener('hashchange', navigate)
})
onUnmounted(() => window.removeEventListener('hashchange', navigate))
</script>

<template>
  <Shell :username="username" @logout="logout">
    <template #sidebar>
      <h3>Tools</h3>
      <button @click="graphOpen = true">Cinematic Flow</button>
      <Spaces v-slot="{ space }">
        <Tree :pages="pages.filter(p => p.space === space.id)" :parent="null" :active="current?.id" />
        <button v-if="creating !== space.id" @click="creating = space.id; parent = null">＋ New page</button>
        <form v-else @submit.prevent="create(space.id)">
          <input v-model="title" aria-label="Page title" required maxlength="240" />
          <Select v-model="parent" label="Parent page" :options="[{ value: null, label: 'No parent' }, ...pages.filter(p => p.space === space.id).map(p => ({ value: p.id, label: p.title }))]" />
          <button type="submit" :disabled="!title.trim()">Create page</button>
          <button type="button" @click="creating = undefined">Cancel</button>
        </form>
      </Spaces>
      <a href="#trash">Trash</a>
    </template>
    <template #breadcrumb><a href="#">Home</a>
      <template v-for="p in branch(pages, current?.id ?? 0)" :key="p.id">
        / <a :href="pageHref(p)">{{ p.title }}</a>
      </template>
    </template>
    <slot />
    <GraphLibrary v-if="graphOpen" @close="graphOpen = false" @saved="graphOpen = false; notice = 'Graph saved.'" />
    <Toast :text="notice" @clear="notice = ''" />
    <Modal v-if="removing" title="Move page to Trash?" :busy="deleting" @cancel="removing = false">
      <p>{{ current?.title }}</p>
      <div class="dms-actions">
        <button autofocus :disabled="deleting" @click="removing = false">Cancel</button>
        <button class="primary" :disabled="deleting" @click="remove">Move to Trash</button>
      </div>
    </Modal>
    <UnsavedChangesModal v-if="pending" @stay="pending = undefined" @discard="discard" />
    <p v-if="error" role="alert">{{ error }}</p>
    <Trash v-if="trash" @restored="notice = 'Page restored.'; selectPage($event)" @purged="notice = 'Page permanently deleted.'" />
    <template v-else-if="current">
      <Modal v-if="moving" title="Move page" @cancel="moving = false">
        <form @submit.prevent="move">
          <Select v-model="destination" label="Destination" :options="[{ value: null, label: 'Space root' }, ...destinations(pages, current.id).map(p => ({ value: p.id, label: p.title }))]" />
          <div class="dms-actions">
            <button type="button" @click="moving = false">Cancel</button>
            <button class="primary" type="submit">Move here</button>
          </div>
        </form>
      </Modal>
      <Page :key="current.id + current.modified" @dirty="markDirty" :page="current" @saved="saved"
        @move="moving = true; destination = null" @delete="removing = true" />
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
</style>
