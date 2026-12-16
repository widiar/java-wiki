<script setup lang="ts">
import { Plus } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import { onMounted, ref } from 'vue'
import { api, message } from './api'

type Space = { id: number; name: string }
const spaces = defineModel<Space[]>({ required: true })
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
    spaces.value = [...spaces.value, space]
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
    <h2>Spaces<button title="New space" aria-label="New space" @click="creating = true"><Plus :size="17" /></button></h2>
    <slot />
    <Modal v-if="creating" title="New space" :busy="busy" @cancel="creating = false">
    <form @submit.prevent="create">
      <input v-model="name" autofocus aria-label="Space name" placeholder="Space name" required maxlength="120" />
      <button :disabled="busy || !name.trim()">Create space</button>
      <button type="button" :disabled="busy" @click="creating = false">Cancel</button>
    </form>
    <p v-if="error" role="alert">{{ error }}</p>
    </Modal>
    <p v-if="error && !creating" role="alert">{{ error }}</p>
  </section>
</template>

<style>
.spaces > h2 { color: var(--muted); font-size: .75rem; text-transform: uppercase; letter-spacing: .08em; display:flex; align-items:center; justify-content:space-between; margin: .8rem .25rem .25rem; }

.workspace :is(input,select,textarea) { background: var(--paper); color: var(--ink); border: 1px solid var(--line); padding: .5rem; max-width: 100%; border-radius: .45rem; font: inherit; }
.workspace form { display: flex; flex-wrap: wrap; align-items: center; gap: .4rem; }
.workspace button[type=submit] { background: var(--tint); color: var(--accent); }
.workspace button:disabled { opacity: .55; cursor: default; }
</style>
