<script setup lang="ts">
import { onMounted, ref } from 'vue'
import Modal from '../../shared/Modal.vue'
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

const emit = defineEmits<{ restored: [id: number]; purged: [] }>()

async function restore(id: number) {
  if (busy.value) return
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
    confirming.value = undefined
    emit('purged')
    removed.value = removed.value.filter(p => p.id !== item.id)
  } catch (e) { error.value = message(e) }
  finally { busy.value = false }
}
</script>

<template>
  <h1>Trash</h1>
  <p>Pages are restored as Private. Choose Public and save to share again.</p>
  <p v-if="error" role="alert">{{ error }}</p>
  <p v-else-if="!removed.length">Trash is empty.</p>
  <section v-for="item in removed" :key="item.id">
    <h2>{{ item.title }}</h2>
    <small>{{ item.space }}</small>
    <button :disabled="busy" @click="restore(item.id)">Restore</button>
    <button @click="confirming = item.id; title = ''">Delete permanently</button>
    <Modal v-if="confirming === item.id" title="Delete permanently?" :busy="busy" @cancel="confirming = undefined">
      <form @submit.prevent="purge(item)">
      <p>This permanently deletes the page and unused images. Type “{{ item.title }}” to continue.</p>
      <input v-model="title" aria-label="Confirm title" autocomplete="off" autofocus />
      <button type="submit" :disabled="busy || title !== item.title">Delete forever</button>
      <button type="button" :disabled="busy" @click="confirming = undefined">Cancel</button>
        <p v-if="error" role="alert">{{ error }}</p>
      </form>
    </Modal>
  </section>
</template>
