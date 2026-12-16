<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import UnsavedChangesModal from '../../shared/UnsavedChangesModal.vue'
import Shell from '../platform/Shell.vue'
import Spaces from './Spaces.vue'
import Trash from './Trash.vue'
import Page from './Page.vue'
import Tree from './Tree.vue'
import { branch, destinations, type Item } from './tree'
import { api, message } from './api'

defineProps<{ username: string }>()
const emit = defineEmits<{ logout: []; dirty: [value: boolean] }>()
const parent = ref<number | null>(null)
type Document = { id: number; title: string; content: string; author: string; modified: string }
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

function saved(page: Document) {
  markDirty(false)
  current.value = page
  const entry = pages.value.find(item => item.id === page.id)
  if (entry) entry.title = page.title
}

function selectPage(id: number) {
  location.hash = 'page-' + id
}

async function remove() {
  if (!current.value || !window.confirm('Pindahkan halaman ke Tempat Sampah?')) return
  try {
    await api('pages/' + current.value.id, 'DELETE')
    location.hash = 'trash'
  } catch (e) {
    error.value = pages.value.some(p => p.parent === current.value?.id)
      ? 'Pindahkan atau hapus halaman anak terlebih dahulu.' : message(e)
  }
}

async function move() {
  try {
    await api('pages/' + current.value?.id + '/move', 'POST', { parent: destination.value })
    await load()
  } catch (e) { error.value = message(e) }
}

async function load() {
  trash.value = location.hash === '#trash'
  moving.value = false
  const serial = ++request
  const id = location.hash.match(/^#page-(\d+)$/)?.[1]
  error.value = ''
  try {
    const items = await api<Item[]>('pages')
    const page = id ? await api<Document>('pages/' + id) : undefined
    if (serial !== request) return
    pages.value = items
    current.value = page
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
      <Spaces v-slot="{ space }">
        <Tree :pages="pages.filter(p => p.space === space.id)" :parent="null" :active="current?.id" />
        <button v-if="creating !== space.id" @click="creating = space.id; parent = null">＋ Halaman baru</button>
        <form v-else @submit.prevent="create(space.id)">
          <input v-model="title" aria-label="Judul halaman" required maxlength="240" />
          <select v-model="parent" aria-label="Halaman induk">
            <option :value="null">Tanpa induk</option>
            <option v-for="p in pages.filter(p => p.space === space.id)" :key="p.id" :value="p.id">{{ p.title }}</option>
          </select>
          <button type="submit" :disabled="!title.trim()">Buat halaman</button>
          <button type="button" @click="creating = undefined">Batal</button>
        </form>
      </Spaces>
      <a href="#trash">Tempat Sampah</a>
    </template>
    <template #breadcrumb><a href="#">Beranda</a>
      <template v-for="p in branch(pages, current?.id ?? 0)" :key="p.id">
        / <a :href="'#page-' + p.id">{{ p.title }}</a>
      </template>
    </template>
    <slot />
    <UnsavedChangesModal v-if="pending" @stay="pending = undefined" @discard="discard" />
    <p v-if="error" role="alert">{{ error }}</p>
    <Trash v-if="trash" @restored="selectPage" />
    <template v-else-if="current">
      <button :disabled="dirty" @click="remove">Hapus</button>
      <button v-if="!moving" :disabled="dirty" @click="moving = true; destination = null">Pindahkan</button>
      <form v-else @submit.prevent="move">
        <select v-model="destination" aria-label="Tujuan">
          <option :value="null">Akar ruang</option>
          <option v-for="p in destinations(pages, current.id)" :key="p.id" :value="p.id">{{ p.title }}</option>
        </select>
        <button :disabled="dirty" type="submit">Pindah ke sini</button>
        <button type="button" @click="moving = false">Batal</button>
      </form>
      <Page :key="current.id + current.modified" @dirty="markDirty" :page="current" @saved="saved" />
    </template>
    <template v-else>
      <h1>Selamat datang, {{ username }}</h1>
      <p>Pilih halaman dari navigasi atau buat ruang kerja untuk mulai menulis.</p>
    </template>
  </Shell>
</template>

<style>
.workspace a { color: var(--accent); overflow-wrap: anywhere; }
.workspace header nav { overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
</style>
