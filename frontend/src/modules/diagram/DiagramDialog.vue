<script setup lang="ts">
import { diagramPages, svgFile, svgSheets, type ExportedPage } from './pages'
import { ref, onMounted, onUnmounted } from 'vue'

const props = defineProps<{ xml: string }>()
const emit = defineEmits<{ cancel: []; save: [xml: string, files: ExportedPage[]] }>()
const dialog = ref<HTMLDialogElement>()
const frame = ref<HTMLIFrameElement>()
const ready = ref(false)
function send(payload: object) {
  frame.value?.contentWindow?.postMessage(JSON.stringify(payload), location.origin)
}
const exporting = ref(false)
const error = ref('')
let timer: number

let serial = 0
let pending: { id: number; resolve: (msg: ExportMessage) => void; reject: () => void } | undefined
type ExportMessage = { xml?: string; data?: string }
const progress = ref('')

function request(format: 'xml' | 'svg' | 'png', xml?: string) {
  return new Promise<ExportMessage>((resolve, reject) => {
    const id = ++serial
    pending = { id, resolve, reject }
    timer = window.setTimeout(() => {
      pending = undefined
      reject(new Error('Export timed out'))
    }, 20000)
    send({ action: 'export', format, xml, requestId: id,
      ...(format === 'svg' && { asText: true, theme: 'light', embedImages: true }) })
  })
}

async function preview(format: 'svg' | 'png', xml: string, single: boolean) {
  const { data } = await request(format, xml)
  if (!data) throw new Error('Missing preview')
  let file: File
  if (format === 'svg') {
    file = svgFile(data)
  } else {
    if (!data.startsWith('data:image/png;base64,')) throw new Error('Invalid PNG')
    const bytes = Uint8Array.from(atob(data.split(',')[1]), c => c.charCodeAt(0))
    file = new File([bytes], 'diagram.png', { type: 'image/png' })
  }
  if (file.size > 5242880) throw new Error('Preview too large')
  const url = URL.createObjectURL(file)
  try {
    const image = new Image()
    image.src = url
    await image.decode()
    if (single && image.naturalWidth <= 1) throw new Error('Empty diagram')
    return file
  } finally { URL.revokeObjectURL(url) }
}

async function apply() {
  if (exporting.value || !ready.value) return
  exporting.value = true
  error.value = ''
  progress.value = 'Exporting…'
  let original: string | undefined
  try {
    const { xml } = await request('xml')
    if (!xml) throw new Error('Missing diagram')
    const pages = diagramPages(xml)
    const sheets = svgSheets(xml)
    original = xml
    const files: ExportedPage[] = []
    for (const [index, sheet] of sheets.entries()) {
      progress.value = 'Exporting page ' + (index + 1) + ' of ' + sheets.length
      let file: File
      try {
        file = await preview('svg', sheet, sheets.length === 1)
      } catch {
        if (!frame.value) return
        file = await preview('png', sheet, sheets.length === 1)
      }
      if (!frame.value) return
      files.push({ name: pages[index]?.name ?? 'Page 1', file })
    }
    emit('save', xml, files)
  } catch {
    // Exporting a sheet loads it in the iframe. Restore the full draft before retrying.
    if (original) send({ action: 'load', xml: original })
    error.value = 'Export failed. Check the diagram and 5 MiB preview limit.'
  } finally {
    exporting.value = false
  }
}

function receive(event: MessageEvent) {
  if (!frame.value || event.origin !== location.origin || event.source !== frame.value.contentWindow) return
  let msg
  try { msg = JSON.parse(event.data) } catch { return }
  if (msg?.event === 'init' && !ready.value) {
    ready.value = true
    send({ action: 'load', xml: props.xml })
  } else if (msg?.event === 'save') {
    apply()
  } else if (pending && msg?.event === 'export' && msg.message?.requestId === pending.id) {
    clearTimeout(timer)
    pending.resolve(msg)
    pending = undefined
  }
}
onMounted(() => {
  window.addEventListener('message', receive)
  dialog.value?.showModal()
})
onUnmounted(() => { clearTimeout(timer); pending?.reject(); window.removeEventListener('message', receive) })
</script>
<template>
  <dialog ref="dialog" class="diagram-dialog" aria-label="Diagram" @cancel="emit('cancel')">
    <div class="tools">
      <strong>Diagram</strong>
      <span v-if="!ready" role="status">Loading local editor…</span>
      <span v-if="exporting" role="status">{{ progress }}</span>
      <span v-if="error" role="alert">{{ error }}</span>
      <button data-apply :disabled="!ready || exporting" @click="apply">Apply</button>
      <button @click="emit('cancel')">Cancel</button>
    </div>
    <iframe ref="frame" :inert="exporting" title="Local diagram editor"
      src="/drawio/index.html?embed=1&proto=json&lang=en&offline=1&stealth=1&noExitBtn=1&saveAndExit=0" />
  </dialog>
</template>
<style>
.workspace dialog.diagram-dialog { width: 96vw; height: 94svh; padding: .6rem; }
.diagram-dialog iframe { border: 0; width: 100%; height: calc(100% - 4rem); }
</style>
