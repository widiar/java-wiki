<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'

const props = defineProps<{ xml: string }>()
const emit = defineEmits<{ cancel: []; save: [xml: string, file: File] }>()
const dialog = ref<HTMLDialogElement>()
const frame = ref<HTMLIFrameElement>()
const ready = ref(false)
function send(payload: object) {
  frame.value?.contentWindow?.postMessage(JSON.stringify(payload), location.origin)
}
const exporting = ref(false)
const error = ref('')
let timer: number

function apply() {
  if (exporting.value || !ready.value) return
  exporting.value = true
  error.value = ''
  timer = window.setTimeout(() => {
    exporting.value = false
    error.value = 'Export timed out. Reopen the diagram.'
  }, 20000)
  send({ action: 'export', format: 'png' })
}

async function receive(event: MessageEvent) {
  if (!frame.value || event.origin !== location.origin || event.source !== frame.value.contentWindow) return
  let msg
  try { msg = JSON.parse(event.data) } catch { return }
  if (msg?.event === 'init' && !ready.value) {
    ready.value = true
    send({ action: 'load', xml: props.xml })
  } else if (msg?.event === 'save') {
    apply()
  } else if (msg?.event === 'export' && exporting.value) {
    clearTimeout(timer)
    try {
      if (!msg.data?.startsWith('data:image/png;base64,') || !msg.xml?.startsWith('<')) throw new Error()
      const image = new Image()
      image.src = msg.data
      await image.decode()
      if (image.naturalWidth <= 1 || !frame.value) throw new Error()
      const data = Uint8Array.from(atob(msg.data.split(',')[1]), c => c.charCodeAt(0))
      if (data.length > 5242880) throw new Error()
      emit('save', msg.xml, new File([data], 'diagram.png', { type: 'image/png' }))
    } catch {
      error.value = 'Export failed. Check the diagram and 5 MiB PNG limit.'
    } finally { exporting.value = false }
  }
}
onMounted(() => {
  window.addEventListener('message', receive)
  dialog.value?.showModal()
})
onUnmounted(() => { clearTimeout(timer); window.removeEventListener('message', receive) })
</script>
<template>
  <dialog ref="dialog" class="diagram-dialog" aria-label="Diagram" @cancel="emit('cancel')">
    <div class="tools">
      <strong>Diagram</strong>
      <span v-if="!ready" role="status">Loading local editor…</span>
      <span v-if="error" role="alert">{{ error }}</span>
      <button data-apply :disabled="!ready || exporting" @click="apply">Apply</button>
      <button @click="emit('cancel')">Cancel</button>
    </div>
    <iframe ref="frame" title="Local diagram editor"
      src="/drawio/index.html?embed=1&proto=json&lang=en&offline=1&stealth=1&noExitBtn=1&saveAndExit=0" />
  </dialog>
</template>
<style>
.workspace dialog.diagram-dialog { width: 96vw; height: 94svh; padding: .6rem; }
.diagram-dialog iframe { border: 0; width: 100%; height: calc(100% - 4rem); }
</style>
