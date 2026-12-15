<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'

const props = defineProps<{ xml: string }>()
const emit = defineEmits<{ cancel: [] }>()
const dialog = ref<HTMLDialogElement>()
const frame = ref<HTMLIFrameElement>()
const ready = ref(false)
function send(payload: object) {
  frame.value?.contentWindow?.postMessage(JSON.stringify(payload), location.origin)
}
function receive(event: MessageEvent) {
  if (!frame.value || event.origin !== location.origin || event.source !== frame.value.contentWindow) return
  let msg
  try { msg = JSON.parse(event.data) } catch { return }
  if (msg?.event === 'init' && !ready.value) {
    ready.value = true
    send({ action: 'load', xml: props.xml })
  }
}
onMounted(() => {
  window.addEventListener('message', receive)
  dialog.value?.showModal()
})
onUnmounted(() => window.removeEventListener('message', receive))
</script>
<template>
  <dialog ref="dialog" class="diagram-dialog" aria-label="Diagram" @cancel="emit('cancel')">
    <div class="tools">
      <strong>Diagram</strong>
      <span v-if="!ready" role="status">Memuat editor lokal…</span>
      <button @click="emit('cancel')">Batal</button>
    </div>
    <iframe ref="frame" title="Editor diagram lokal"
      src="/drawio/index.html?embed=1&proto=json&lang=id&offline=1&stealth=1&noExitBtn=1&saveAndExit=0" />
  </dialog>
</template>
<style>
.workspace dialog.diagram-dialog { width: 96vw; height: 94svh; padding: .6rem; }
.diagram-dialog iframe { border: 0; width: 100%; height: calc(100% - 4rem); }
</style>
