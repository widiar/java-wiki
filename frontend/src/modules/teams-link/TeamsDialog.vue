<script setup lang="ts">
import { ref } from 'vue'
import Modal from '../../shared/Modal.vue'
import { teamsUrl } from './teams'

const props = defineProps<{ initial: { url: string; label: string } }>()
const emit = defineEmits<{ save: [url: string, label: string]; cancel: [] }>()
const url = ref(props.initial.url)
const label = ref(props.initial.label)

</script>
<template>
  <Modal class="teams-dialog" title="Teams link" @cancel="emit('cancel')">
    <form @submit.prevent="emit('save', url.trim(), label.trim())">
      <label>Teams or SharePoint URL<input v-model="url" type="url" required /></label>
      <label>Display name<input v-model="label" required /></label>
      <p v-if="url && !teamsUrl(url.trim())" role="alert">Use an HTTPS Teams or SharePoint URL.</p>
      <button type="button" @click="emit('cancel')">Cancel</button>
      <button type="submit" :disabled="!teamsUrl(url.trim()) || !label.trim()">Apply</button>
    </form>
  </Modal>
</template>
<style>
.workspace dialog { color: var(--ink); background: var(--paper); border: 1px solid var(--line); border-radius: 1rem; width: min(28rem, 94vw); padding: 1.5rem; }
.workspace dialog::backdrop { background: #102a4477; }
.workspace .teams-dialog :is(label, input) { display: block; width: 100%; margin-bottom: .6rem; }
.teams-card { display: flex; flex-wrap: wrap; justify-content: space-between; padding: 1rem; border-radius: .5rem; border: 1px solid var(--line); text-decoration: none; }
</style>
