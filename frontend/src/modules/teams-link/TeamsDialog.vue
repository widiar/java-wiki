<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { teamsUrl } from './teams'

const props = defineProps<{ initial: { url: string; label: string } }>()
const emit = defineEmits<{ save: [url: string, label: string]; cancel: [] }>()
const url = ref(props.initial.url)
const label = ref(props.initial.label)
const dialog = ref<HTMLDialogElement>()
onMounted(() => dialog.value?.showModal())
</script>
<template>
  <dialog ref="dialog" aria-labelledby="teams-title" @cancel="emit('cancel')">
    <h2 id="teams-title">Tautan file Teams</h2>
    <form @submit.prevent="emit('save', url.trim(), label.trim())">
      <label>Alamat Teams atau SharePoint<input v-model="url" type="url" required /></label>
      <label>Nama tampilan<input v-model="label" required /></label>
      <p v-if="url && !teamsUrl(url.trim())" role="alert">Gunakan alamat HTTPS Teams atau SharePoint.</p>
      <button type="button" @click="emit('cancel')">Batal</button>
      <button type="submit" :disabled="!teamsUrl(url.trim()) || !label.trim()">Terapkan</button>
    </form>
  </dialog>
</template>
<style>
.workspace dialog { color: var(--ink); background: var(--paper); border: 1px solid var(--line); border-radius: 1rem; width: min(28rem, 94vw); padding: 1.5rem; }
.workspace dialog::backdrop { background: #102a4477; }
.workspace dialog :is(label, input) { display: block; width: 100%; margin-bottom: .6rem; }
.teams-card { display: flex; flex-wrap: wrap; justify-content: space-between; padding: 1rem; border-radius: .5rem; border: 1px solid var(--line); text-decoration: none; }
</style>
