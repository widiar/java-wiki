<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api, message } from './api'

type Removed = { id: number; title: string; space: string }
const removed = ref<Removed[]>([])
const confirming = ref<number>()
const title = ref('')
const error = ref('')
const busy = ref(false)

async function load() {
  try { removed.value = await api<Removed[]>('trash') }
  catch (e) { error.value = message(e) }
}
onMounted(load)

const emit = defineEmits<{ restored: [id: number] }>()

async function restore(id: number) {
  busy.value = true
  try {
    await api('trash/' + id + '/restore', 'POST')
    emit('restored', id)
  } catch (e) { error.value = message(e) }
  finally { busy.value = false }
}

async function purge(item: Removed) {
  if (busy.value || title.value !== item.title) return
  busy.value = true
  error.value = ''
  try {
    await api('trash/' + item.id, 'DELETE', { title: title.value })
    removed.value = removed.value.filter(p => p.id !== item.id)
  } catch (e) { error.value = message(e) }
  finally { busy.value = false }
}
</script>

<template>
  <h1>Tempat Sampah</h1>
  <p v-if="error" role="alert">{{ error }}</p>
  <p v-else-if="!removed.length">Tempat sampah kosong.</p>
  <section v-for="item in removed" :key="item.id">
    <h2>{{ item.title }}</h2>
    <small>{{ item.space }}</small>
    <button :disabled="busy" @click="restore(item.id)">Pulihkan</button>
    <button @click="confirming = item.id; title = ''">Hapus permanen</button>
    <form v-if="confirming === item.id" @submit.prevent="purge(item)">
      <p>Halaman dan gambar yang tidak dipakai lagi akan hilang selamanya. Ketik judul persis untuk melanjutkan.</p>
      <input v-model="title" aria-label="Konfirmasi judul" autocomplete="off" />
      <button type="submit" :disabled="busy || title !== item.title">Hapus selamanya</button>
      <button type="button" @click="confirming = undefined">Batal</button>
    </form>
  </section>
</template>
