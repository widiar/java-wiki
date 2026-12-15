<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import Shell from '../platform/Shell.vue'
import Spaces from './Spaces.vue'
import Page from './Page.vue'
import { api, message } from './api'

defineProps<{ username: string }>()
defineEmits<{ logout: [] }>()
type Item = { id: number; space: number; parent: number | null; title: string }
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
    const id = await api<number>('pages', 'POST', { space, title: title.value })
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
        <div v-for="item in pages.filter(p => p.space === space.id)" :key="item.id">
          <a :href="'#page-' + item.id">{{ item.title }}</a>
        </div>
        <button v-if="creating !== space.id" @click="creating = space.id">＋ Halaman baru</button>
        <form v-else @submit.prevent="create(space.id)">
          <input v-model="title" aria-label="Judul halaman" required maxlength="240" />
          <button type="submit" :disabled="!title.trim()">Buat halaman</button>
          <button type="button" @click="creating = undefined">Batal</button>
        </form>
      </Spaces>
    </template>
    <template #breadcrumb>{{ current?.title ?? 'Beranda' }}</template>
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
