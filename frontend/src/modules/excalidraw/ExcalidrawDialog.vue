<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import type { Drawing } from './mount'

const props = defineProps<{ scene: string }>()
const emit = defineEmits<{ cancel: []; save: [scene: string, file: File] }>()
const host = ref<HTMLElement>()
const title = ref<HTMLElement>()
const drawing = ref<Drawing>()
const busy = ref(false)
const error = ref('')
const app = document.getElementById('app')
let closed = false

async function apply() {
  if (!drawing.value || busy.value) return
  busy.value = true
  error.value = ''
  try {
    const { scene, file } = await drawing.value.save()
    if (!closed) emit('save', scene, file)
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    busy.value = false
  }
}

onMounted(async () => {
  // Excalidraw opens its own dialogs in body, so a native modal would cover them.
  if (app) app.inert = true
  title.value?.focus()
  try {
    Object.assign(window, { EXCALIDRAW_ASSET_PATH: '/assets/excalidraw/' })
    const { mountExcalidraw } = await import('./mount')
    if (closed || !host.value) return
    const mounted = await mountExcalidraw(host.value, props.scene)
    if (closed) mounted.unmount()
    else drawing.value = mounted
  } catch {
    error.value = 'Could not open the Excalidraw editor.'
  }
})
onUnmounted(() => {
  closed = true
  if (app) app.inert = false
  drawing.value?.unmount()
})
</script>
<template>
  <Teleport to="body">
    <div class="excalidraw-dialog" role="dialog" aria-modal="true" aria-label="Excalidraw">
      <div class="bar">
        <strong ref="title" tabindex="-1">Excalidraw</strong>
        <span v-if="!drawing && !error" role="status">Loading local editor…</span>
        <span v-if="busy" role="status">Exporting…</span>
        <span v-if="error" role="alert">{{ error }}</span>
        <button type="button" data-apply :disabled="!drawing || busy" @click="apply">Apply</button>
        <button type="button" @click="emit('cancel')">Cancel</button>
      </div>
      <div ref="host" class="host" :inert="busy" />
    </div>
  </Teleport>
</template>
<style scoped>
/* Below Excalidraw's own dialogs, which use 1000. */
.excalidraw-dialog { position:fixed; inset:0; z-index:900; display:flex; flex-direction:column; background:white; color:#1c304a; }
.bar { display:flex; align-items:center; gap:.6rem; padding:.5rem 1rem; border-bottom:1px solid #dbe4ef; }
.bar strong { margin-right:auto; outline:0; }
.bar button { border:1px solid #dbe4ef; border-radius:.5rem; background:#f5f8fc; color:inherit; padding:.5rem .9rem; }
.bar button[data-apply] { background:#174f96; color:white; }
.bar button:disabled { opacity:.5; }
.host { flex:1; min-height:0; }
</style>
