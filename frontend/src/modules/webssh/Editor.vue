<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Save, Download } from '@lucide/vue'
import { EditorView, basicSetup } from 'codemirror'
import { EditorState, type Text } from '@codemirror/state'
import { keymap } from '@codemirror/view'
import { StreamLanguage } from '@codemirror/language'
import { oneDark } from '@codemirror/theme-one-dark'
import { request } from '../wiki/api'
import { connectionPath, sftpMessage } from './ssh'
import { EDIT_LIMIT, decodeText, encodeText, syntax } from './editor'

const props = defineProps<{ connection: string; path: string; name: string; active: boolean }>()
const emit = defineEmits<{ dirty: [value: boolean]; saving: [value: boolean]; download: [] }>()
const box = ref<HTMLElement>()
const loading = ref(true)
const unsupported = ref('')
const error = ref('')
const notice = ref('')
const saving = ref(false)
const ready = ref(false)
const lineEnding = ref('LF')
let bom = false
let view: EditorView | undefined
let saved: Text | undefined

async function save() {
  if (!view || saving.value) return
  const doc = view.state.doc
  // sliceDoc joins with the file's own line separator; doc.toString() would turn CRLF into LF.
  const body = encodeText(view.state.sliceDoc(), bom)
  if (body.size > EDIT_LIMIT) { error.value = 'The file is larger than 2 MB and cannot be saved from the editor.'; return }
  saving.value = true
  emit('saving', true)
  error.value = notice.value = ''
  try {
    await request(connectionPath(props.connection, 'file', props.path), 'PUT', body)
    saved = doc
    // Typing during the save keeps the tab dirty.
    emit('dirty', view?.state.doc !== doc)
    notice.value = 'Saved'
  } catch (e) { error.value = sftpMessage(e) + ' Your changes are still here; save again.' }
  finally { saving.value = false; emit('saving', false) }
}

// The tab can close while the file downloads; then no editor may be created afterwards.
let unmounted = false
onMounted(async () => {
  try {
    const response = await request(connectionPath(props.connection, 'download', props.path))
    const file = decodeText(new Uint8Array(await response.arrayBuffer()))
    if (unmounted) return
    if (!file) { unsupported.value = 'This is a binary or non UTF-8 file and cannot be edited.'; return }
    bom = file.bom
    lineEnding.value = file.crlf ? 'CRLF' : 'LF'
    const parser = await syntax(props.name)
    if (unmounted) return
    view = new EditorView({
      parent: box.value!,
      state: EditorState.create({
        doc: file.text,
        extensions: [
          basicSetup, oneDark,
          keymap.of([{ key: 'Mod-s', preventDefault: true, run: () => { save(); return true } }]),
          ...(file.crlf ? [EditorState.lineSeparator.of('\r\n')] : []),
          ...(parser ? [StreamLanguage.define(parser)] : []),
          EditorView.theme({ '&': { height: '100%' }, '.cm-scroller': { overflow: 'auto' } }),
          EditorView.updateListener.of(update => {
            if (update.docChanged) { notice.value = ''; emit('dirty', update.state.doc !== saved) }
          }),
        ],
      }),
    })
    saved = view.state.doc
    ready.value = true
    if (props.active) view.focus()
  } catch (e) { error.value = sftpMessage(e) }
  finally { loading.value = false }
})
watch(() => props.active, active => { if (active) view?.focus() })
onBeforeUnmount(() => { unmounted = true; view?.destroy() })
</script>

<template>
  <div class="ssh-editor">
    <div class="bar">
      <code :title="path">{{ path }}</code>
      <span v-if="!unsupported && !loading">UTF-8{{ bom ? ' BOM' : '' }} · {{ lineEnding }}</span>
      <span v-if="notice" role="status">{{ notice }}</span>
      <button v-if="!unsupported && !loading" class="primary" :disabled="!ready || saving" title="Save (Ctrl+S)" @click="save">
        <Save :size="15" aria-hidden="true" />{{ saving ? 'Saving…' : 'Save' }}
      </button>
    </div>
    <p v-if="error" role="alert" class="problem">{{ error }}</p>
    <p v-if="loading" class="info">Loading…</p>
    <div v-if="unsupported" class="info">
      <p>{{ unsupported }}</p>
      <button @click="emit('download')"><Download :size="15" aria-hidden="true" />Download instead</button>
    </div>
    <div ref="box" class="code" />
  </div>
</template>

<style scoped>
.ssh-editor { flex: 1; min-width: 0; min-height: 0; display: flex; flex-direction: column; background: #282c34; color: #abb2bf; }
.bar { display: flex; align-items: center; gap: 1rem; padding: .35rem .75rem; border-bottom: 1px solid #3a4658; font-size: .8rem; }
.bar code { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.workspace .bar button { display: flex; gap: .35rem; align-items: center; padding: .3rem .7rem; }
.problem { margin: 0; padding: .4rem .75rem; background: #4a1f24; color: #ffd7d7; font-size: .85rem; }
.info { padding: 1rem; }
.workspace .info button { display: flex; gap: .35rem; align-items: center; color: #e6effc; border: 1px solid #3a4658; }
.code { flex: 1; min-height: 0; overflow: hidden; }
</style>
