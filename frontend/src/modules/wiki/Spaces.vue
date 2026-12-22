<script setup lang="ts">
import { ArrowUp, ArrowDown, Folder, Pencil, Plus, Trash2 } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import { onMounted, ref } from 'vue'
import { api, message, RequestError } from './api'

type Space = { id: number; name: string; slug: string; icon?: string | null }
const spaces = defineModel<Space[]>({ required: true })
defineProps<{ draftSpace?: number }>()
const emit = defineEmits<{ reorder: [id: number, before: number | null]; notice: [text: string]; renamed: [space: Space]; removed: [id: number] }>()
const dialog = ref<'actions' | 'create' | 'rename' | 'delete'>()
const selected = ref<Pick<Space, 'id' | 'name'>>()
const name = ref('')
const error = ref('')
const busy = ref(false)

onMounted(async () => {
  try { spaces.value = await api<Space[]>('spaces') }
  catch (e) { error.value = message(e) }
})

function manageSpace(space?: Pick<Space, 'id' | 'name'>) {
  selected.value = space
  name.value = space?.name ?? ''
  error.value = ''
  dialog.value = space ? 'actions' : 'create'
}

function shift(id: number, step: number) {
  const index = spaces.value.findIndex(space => space.id === id)
  if (!spaces.value[index + step]) return
  emit('reorder', id, spaces.value[step < 0 ? index - 1 : index + 2]?.id ?? null)
  close()
}

function close() {
  dialog.value = undefined
  error.value = ''
}

async function save() {
  if (!name.value.trim() || busy.value) return
  const target = selected.value
  busy.value = true
  error.value = ''
  try {
    const data = { name: name.value.trim() }
    const space = target
      ? await api<Space>('spaces/' + target.id, 'PUT', data)
      : await api<Space>('spaces', 'POST', data)
    spaces.value = target ? spaces.value.map(s => s.id === target.id ? space : s) : [...spaces.value, space]
    if (target) emit('renamed', space)
    emit('notice', target ? 'Space renamed.' : 'Space created.')
    close()
  } catch (e) {
    error.value = e instanceof RequestError && e.status === 409 ? 'This space name is already in use. Check the sidebar and Trash.' : message(e)
  } finally { busy.value = false }
}

async function remove() {
  const target = selected.value
  if (!target || busy.value || dialog.value !== 'delete') return
  busy.value = true
  error.value = ''
  try {
    const result = await api<{ permanent: boolean }>('spaces/' + target.id, 'DELETE')
    spaces.value = spaces.value.filter(s => s.id !== target.id)
    emit('removed', target.id)
    emit('notice', result.permanent ? 'Space permanently deleted.' : 'Space moved to Trash.')
    close()
  } catch (e) {
    error.value = message(e)
  } finally { busy.value = false }
}
</script>

<template>
  <section class="spaces">
    <h2>Spaces<button title="New space" aria-label="New space" @click="manageSpace()"><Plus :size="17" /></button></h2>
    <slot :manage-space="manageSpace" />
    <Modal v-if="dialog === 'actions' && selected" :icon="Folder" :title="selected.name" @cancel="close">
      <button @click="dialog = 'rename'"><Pencil :size="16" />Rename space</button>
      <button :disabled="spaces[0]?.id === selected.id" @click="shift(selected.id, -1)"><ArrowUp :size="16" />Move up</button>
      <button :disabled="spaces.at(-1)?.id === selected.id" @click="shift(selected.id, 1)"><ArrowDown :size="16" />Move down</button>
      <button @click="dialog = 'delete'"><Trash2 :size="16" />Delete space</button>
      <div class="dms-actions"><button @click="close">Cancel</button></div>
    </Modal>
    <Modal v-else-if="dialog === 'create' || dialog === 'rename'" :title="selected ? 'Rename space' : 'New space'" :busy="busy" @cancel="close">
      <form @submit.prevent="save">
        <p v-if="selected">Page URLs will update automatically. Existing links will still work.</p>
        <input v-model="name" autofocus aria-label="Space name" placeholder="Space name" required maxlength="120" :disabled="busy" />
        <p v-if="error" role="alert">{{ error }}</p>
        <div class="dms-actions">
          <button type="button" :disabled="busy" @click="close">Cancel</button>
          <button type="submit" :disabled="busy || !name.trim() || name.trim() === selected?.name">{{ selected ? 'Rename space' : 'Create space' }}</button>
        </div>
      </form>
    </Modal>
    <Modal v-else-if="dialog === 'delete' && selected" title="Delete space?" :busy="busy" @cancel="close">
      <p>If “{{ selected.name }}” has any pages, including pages in Trash, the space will move to Trash.</p>
      <p><strong>Empty spaces are permanently deleted.</strong> This cannot be undone.</p>
      <p v-if="selected.id === draftSpace" role="alert">Save or discard your changes to this page first.</p>
      <p v-if="error" role="alert">{{ error }}</p>
      <div class="dms-actions">
        <button :disabled="busy" @click="close">Cancel</button>
        <button class="primary" :disabled="busy || selected.id === draftSpace" @click="remove">Delete space</button>
      </div>
    </Modal>
    <p v-else-if="error" role="alert">{{ error }}</p>
  </section>
</template>

<style>
.spaces > h2 { color: var(--muted); font-size: .75rem; text-transform: uppercase; letter-spacing: .08em; display:flex; align-items:center; justify-content:space-between; margin: .8rem .25rem .25rem; }

.workspace :is(input,select,textarea) { background: var(--paper); color: var(--ink); border: 1px solid var(--line); padding: .5rem; max-width: 100%; border-radius: .45rem; font: inherit; }
.workspace form { display: flex; flex-wrap: wrap; align-items: center; gap: .4rem; }
.workspace button[type=submit] { background: var(--tint); color: var(--accent); }
.workspace button:disabled { opacity: .55; cursor: default; }
</style>
