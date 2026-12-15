<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import Shell from '../platform/Shell.vue'
import Spaces from './Spaces.vue'
import Page from './Page.vue'
import Tree from './Tree.vue'
import { branch, type Item } from './tree'
import { api, message } from './api'

defineProps<{ username: string }>()
defineEmits<{ logout: [] }>()
const parent = ref<number | null>(null)
type Document = { id: number; title: string; content: string; author: string; modified: string }
const pages = ref<Item[]>([])
const current = ref<Document>()
const error = ref('')
const creating = ref<number>()
const title = ref('')
let request = 0

async function load() {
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
  window.addEventListener('hashchange', load)
})
onUnmounted(() => window.removeEventListener('hashchange', load))
</script>

<template>
  <Shell :username="username" @logout="$emit('logout')">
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
    </template>
    <template #breadcrumb><a href="/">Beranda</a>
      <template v-for="p in branch(pages, current?.id ?? 0)" :key="p.id">
        / <a :href="'#page-' + p.id">{{ p.title }}</a>
      </template>
    </template>
    <slot />
    <p v-if="error" role="alert">{{ error }}</p>
    <Page v-else-if="current" :key="current.id" :page="current" />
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
