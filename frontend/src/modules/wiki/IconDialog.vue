<script setup lang="ts">
import { onMounted, ref } from 'vue'
import dataSource from 'emoji-picker-element-data/en/emojibase/data.json?url'
import Modal from '../../shared/Modal.vue'

defineProps<{ name: string; icon?: string | null; busy?: boolean; error?: string }>()
const emit = defineEmits<{ pick: [icon: string | null]; close: [] }>()
const host = ref<HTMLElement>()
const failed = ref(false)
onMounted(async () => {
  try {
    const { Picker } = await import('emoji-picker-element')
    // The bundled data keeps the picker working without internet access.
    const picker = new Picker({ dataSource })
    picker.className = 'light'
    picker.addEventListener('emoji-click', event => { if (event.detail.unicode) emit('pick', event.detail.unicode) })
    host.value?.append(picker)
  } catch { failed.value = true }
})
</script>

<template>
  <Modal :title="'Icon for ' + name" :busy="busy" @cancel="emit('close')">
    <div ref="host" class="icon-picker" :inert="busy" />
    <p v-if="failed" role="alert">Could not load the emoji picker. Try again.</p>
    <p v-if="error" role="alert">{{ error }}</p>
    <div class="dms-actions">
      <button v-if="icon" type="button" :disabled="busy" @click="emit('pick', null)">Use default icon</button>
      <button type="button" :disabled="busy" @click="emit('close')">Cancel</button>
    </div>
  </Modal>
</template>

<style>
.icon-picker { height: min(22rem, 55dvh); }
.icon-picker emoji-picker {
  width: 100%; height: 100%; --border-radius: .6rem;
  --background: var(--paper); --border-color: var(--line); --indicator-color: var(--accent); --outline-color: var(--accent);
  --button-hover-background: var(--tint); --button-active-background: var(--tint); --category-font-color: var(--ink);
  --input-font-color: var(--ink); --input-border-color: var(--line); --input-placeholder-color: var(--muted);
}
</style>
