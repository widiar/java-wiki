<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api, message } from './api'

type Space = { id: number; name: string }
const spaces = ref<Space[]>([])
const creating = ref(false)
const name = ref('')
const error = ref('')
const busy = ref(false)

onMounted(async () => {
  try { spaces.value = await api<Space[]>('spaces') }
  catch (e) { error.value = message(e) }
})

async function create() {
  if (!name.value.trim() || busy.value) return
  busy.value = true
  error.value = ''
  try {
    const space = await api<Space>('spaces', 'POST', { name: name.value })
    spaces.value.push(space)
    name.value = ''
    creating.value = false
  } catch (e) {
    error.value = message(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <section class="spaces">
    <h2>Ruang kerja</h2>
    <section v-for="space in spaces" :key="space.id">
      <strong>{{ space.name }}</strong>
      <slot :space="space" />
    </section>
    <button v-if="!creating" @click="creating = true">＋ Ruang baru</button>
    <form v-else @submit.prevent="create">
      <input v-model="name" aria-label="Nama ruang" placeholder="Nama ruang" required maxlength="120" />
      <button :disabled="busy || !name.trim()">Buat ruang</button>
      <button type="button" @click="creating = false">Batal</button>
    </form>
    <p v-if="error" role="alert">{{ error }}</p>
  </section>
</template>

<style>
.spaces h2 { color: var(--muted); font-size: .75rem; text-transform: uppercase; letter-spacing: .08em; margin: 2rem 0 1rem; }
.spaces section { margin: .9rem 0; overflow-wrap: anywhere; }
.workspace :is(input,select,textarea) { background: var(--paper); color: var(--ink); border: 1px solid var(--line); padding: .5rem; max-width: 100%; border-radius: .45rem; font: inherit; }
.workspace form { display: flex; flex-wrap: wrap; align-items: center; gap: .4rem; }
.workspace button[type=submit] { background: var(--tint); color: var(--accent); }
.workspace button:disabled { opacity: .55; cursor: default; }
</style>
