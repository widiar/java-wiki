<script setup lang="ts">
import { computed, ref } from 'vue'
import { Plus, X } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import { validCardUrl, type CardData } from './linkCard'

const props = defineProps<{ initial?: CardData }>()
const emit = defineEmits<{ cancel: []; save: [data: CardData] }>()
const title = ref(props.initial?.title ?? '')
const description = ref(props.initial?.description ?? '')
const links = ref(props.initial?.links.map(link => ({ ...link })) ?? [{ label: '', url: '' }])
const invalid = computed(() => links.value.some(link => !link.label.trim() || !validCardUrl(link.url.trim())))
function save() {
  if (!title.value.trim() || invalid.value) return
  emit('save', { title: title.value.trim(), description: description.value.trim(),
    links: links.value.map(link => ({ label: link.label.trim(), url: link.url.trim() })) })
}
</script>

<template>
  <Modal class="link-card-dialog" :title="initial ? 'Edit link card' : 'New link card'" @cancel="emit('cancel')">
    <form class="card-form" @submit.prevent="save">
      <label>Title<input v-model="title" autofocus required placeholder="OCP" /></label>
      <label>Description (optional)<input v-model="description" placeholder="Manage deployments and pods" /></label>
      <div v-for="(link, i) in links" :key="i" class="link-fields">
        <label>Label<input v-model="link.label" required placeholder="DEV" /></label>
        <label>URL<input v-model="link.url" required type="url" placeholder="https://" /></label>
        <button type="button" :disabled="links.length === 1" :aria-label="'Remove link ' + (i+1)" @click="links.splice(i, 1)"><X :size="16" /></button>
        <small v-if="link.url && !validCardUrl(link.url.trim())" role="alert">Enter an HTTP or HTTPS URL without credentials.</small>
      </div>
      <button type="button" @click="links.push({ label: '', url: '' })"><Plus :size="16" />Add link</button>
      <div class="dms-actions">
        <button type="button" @click="emit('cancel')">Cancel</button>
        <button class="primary" type="submit" :disabled="!title.trim() || invalid">{{ initial ? 'Apply' : 'Insert' }}</button>
      </div>
    </form>
  </Modal>
</template>

<style>
.dms-modal.link-card-dialog { width: min(36rem, 94vw); max-height: 90dvh; overflow: auto; box-sizing: border-box; }
.workspace form.card-form { display: grid; grid-template-columns: minmax(0, 1fr); gap: .6rem; }
.card-form > button { justify-self: start; color: var(--accent); }
.link-fields { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 2fr) auto; gap: .5rem; align-items: end; }
.link-fields button { margin-bottom: .6rem; }
.link-fields small { grid-column: 1/-1; }
@media (max-width: 480px) {
  .link-fields { grid-template-columns: minmax(0, 1fr) auto; }
  .link-fields label:last-of-type { grid-row: 2; grid-column: 1/-1; }
}
</style>
