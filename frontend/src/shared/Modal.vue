<script setup lang="ts">
import { onMounted, onBeforeUnmount, ref, useId, type Component } from 'vue'
defineProps<{ title: string; icon?: Component; busy?: boolean }>()
defineEmits<{ cancel: [] }>()
const id = useId()
const dialog = ref<HTMLDialogElement>()
const previous = document.activeElement
onMounted(() => {
  const el = dialog.value!
  if (el.showModal) el.showModal()
  else el.open = true
  el.querySelector<HTMLElement>('[autofocus]')?.focus()
})
onBeforeUnmount(() => {
  dialog.value?.close?.()
  if (previous instanceof HTMLElement && previous.isConnected) previous.focus()
})
</script>
<template>
  <dialog ref="dialog" class="dms-modal" :aria-labelledby="id" @cancel.prevent="!busy && $emit('cancel')">
    <h2 :id="id"><component v-if="icon" :is="icon" :size="21" aria-hidden="true" />{{ title }}</h2>
    <slot />
  </dialog>
</template>
<style>
.dms-modal { overflow: visible; width: min(28rem, 90vw); border: 1px solid var(--line); border-radius: 1rem; padding: 1.5rem;
  background: var(--paper); color: var(--ink); box-shadow: 0 1rem 4rem #06153d33; }
.dms-modal::backdrop { background: #08172f7d; }
.dms-modal h2 svg { flex: none; color: var(--accent); }
.dms-modal h2 { display: flex; align-items: center; gap: .6rem; overflow-wrap: anywhere; font-size: 1.25rem; margin: 0 0 1rem; }
.dms-modal input:not([type=checkbox]), .dms-modal select { width: 100%; box-sizing: border-box; padding: .6rem; margin: .5rem 0; }
.dms-actions { display: flex; gap: .5rem; margin-top: 1.25rem; justify-content: end; }
.workspace button.primary { background: var(--accent); color: var(--paper); }
.workspace button:disabled { opacity: .5; cursor: default; }
</style>
