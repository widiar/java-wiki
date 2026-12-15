<script setup lang="ts">
import { ref, watch, onMounted, onUnmounted } from 'vue'
import { EditorContent, useEditor } from '@tiptap/vue-3'
import StarterKit from '@tiptap/starter-kit'
import Toolbar from '../editor/Toolbar.vue'
import { Color, TextStyle } from '@tiptap/extension-text-style'
import Highlight from '@tiptap/extension-highlight'
import { api, message } from './api'

export type WikiPage = { id: number; title: string; content: string; author: string; modified: string }
const props = defineProps<{ page: WikiPage }>()
const emit = defineEmits<{ saved: [page: WikiPage]; dirty: [value: boolean] }>()
const busy = ref(false)
const dirty = ref(false)
function warn(event: BeforeUnloadEvent) {
  if (dirty.value) {
    event.preventDefault()
    event.returnValue = true
  }
}
watch(dirty, value => emit('dirty', value))
onMounted(() => window.addEventListener('beforeunload', warn))
onUnmounted(() => window.removeEventListener('beforeunload', warn))
const editing = ref(false)
const title = ref(props.page.title)
watch(title, () => { dirty.value = true })
const error = ref('')
const editor = useEditor({
  extensions: [StarterKit.configure({ link: { openOnClick: false, defaultProtocol: "https" } }), TextStyle, Color, Highlight],
  content: JSON.parse(props.page.content),
  editable: false,
  onUpdate: () => { dirty.value = true },
  enableContentCheck: true,
  onContentError: () => { error.value = 'Isi halaman tidak dikenali. Penyuntingan diblokir.' },
})

function edit() {
  editing.value = true
  editor.value?.setEditable(true, false)
}

async function save() {
  if (!editor.value || busy.value) return
  busy.value = true
  error.value = ''
  editor.value.setEditable(false, false)
  try {
    const saved = await api<WikiPage>('pages/' + props.page.id, 'PUT', {
      title: title.value, modified: props.page.modified, content: editor.value.getJSON(),
    })
    editing.value = false
    dirty.value = false
    editor.value.setEditable(false, false)
    emit('saved', saved)
  } catch (e) {
    error.value = message(e)
    editor.value?.setEditable(true, false)
  } finally { busy.value = false }
}
</script>

<template>
  <article>
    <div class="page-actions">
      <span v-if="dirty" role="status">{{ busy ? "Menyimpan…" : "Belum disimpan" }}</span>
      <small>Oleh {{ page.author }}</small>
      <button v-if="!editing" :disabled="!!error" @click="edit">Sunting</button>
      <button v-else data-save :disabled="busy || !title.trim()" @click="save">Simpan</button>
    </div>
    <p v-if="error" role="alert">{{ error }}</p>
    <input v-if="editing" v-model="title" :disabled="busy" class="page-title" aria-label="Judul" maxlength="240" />
    <h1 v-else>{{ page.title }}</h1>
    <Toolbar v-if="editing && editor && !busy" :editor="editor" />
    <EditorContent :editor="editor" />
  </article>
</template>

<style>
.page-actions { display: flex; align-items: center; justify-content: space-between; color: var(--muted); }
.workspace .page-actions button { background: var(--accent); color: var(--paper); padding-inline: 1.25rem; }
.workspace input.page-title { margin: 1rem 0; font-size: 2rem; font-weight: 700; width: 100%; }
.tiptap { line-height: 1.75; min-height: 12rem; }
.tiptap[contenteditable=true] { padding: 1rem; border: 1px solid var(--line); border-radius: .6rem; }
</style>
