<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RotateCcw, Trash2 } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import { api, message } from './api'

type Space = { id: number; name: string; slug: string }
const spaces = ref<Space[]>([])
type Removed = { id: number; title: string; space: string }
const removed = ref<Removed[]>([])
const confirming = ref<number>()
const title = ref('')
const error = ref('')
const busy = ref(false)

async function load() {
  try {
    const [pages, trashed] = await Promise.all([api<Removed[]>('trash'), api<Space[]>('spaces/trash')])
    removed.value = pages
    spaces.value = trashed
  }
  catch (e) { error.value = message(e) }
}
onMounted(load)

const emit = defineEmits<{ restored: [id: number]; purged: []; spaceRestored: [space: Space] }>()

async function restoreSpace(space: Space) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    await api('spaces/' + space.id + '/restore', 'POST')
    emit('spaceRestored', space)
    await load()
  } catch (e) { error.value = message(e) }
  finally { busy.value = false }
}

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
  <p>Individual pages are restored as Private.</p>
  <p v-if="error" role="alert">{{ error }}</p>
  <p v-else-if="!removed.length && !spaces.length">Trash is empty.</p>
  <section v-for="space in spaces" :key="'space-' + space.id" class="trash-row">
    <div class="trash-info">
      <h2>{{ space.name }}</h2>
      <small>Restore original visibility. Visitors can read Public pages again. Private pages stay private.</small>
    </div>
    <button :disabled="busy" :aria-label="'Restore space ' + space.name" title="Restore space" @click="restoreSpace(space)">
      <RotateCcw :size="17" aria-hidden="true" />Restore space
    </button>
  </section>
  <section v-for="item in removed" :key="item.id" class="trash-row">
    <div class="trash-info">
      <h2>{{ item.title }}</h2>
      <small>{{ item.space }}</small>
    </div>
    <button :disabled="busy" aria-label="Restore" title="Restore" @click="restore(item.id)">
      <RotateCcw :size="17" aria-hidden="true" />
    </button>
    <button :disabled="busy" class="purge" aria-label="Delete permanently" title="Delete permanently"
      @click="confirming = item.id; title = ''">
      <Trash2 :size="17" aria-hidden="true" />
    </button>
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

<style scoped>
.trash-row { display: flex; align-items: center; gap: .35rem; padding: .85rem 0; border-bottom: 1px solid var(--line); }
.trash-info { flex: 1; min-width: 0; color: var(--muted); }
.trash-info h2 { margin: 0 0 .2rem; color: var(--ink); font-size: 1rem; }
.trash-row > button { color: var(--muted); min-width: 2.5rem; min-height: 2.5rem; justify-content: center; }
.trash-row > .purge:is(:hover,:focus-visible) { color: #aa2032; background: #ffe5e8; }
</style>
