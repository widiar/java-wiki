<script setup lang="ts">
import { ref, watch, onMounted, onUnmounted } from 'vue'
import { EditorContent, useEditor } from '@tiptap/vue-3'
import { blocks, extensions } from '../editor/blocks'
import Toolbar from '../editor/Toolbar.vue'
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
const inserting = ref(false)
const editor = useEditor({
  extensions,
  editorProps: {
    handleKeyDown(view, event) {
      if (event.key === '/' && view.editable && view.state.selection.$from.parent.content.size === 0) {
        inserting.value = true
        return true
      }
      return false
    },
  },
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
    <Toolbar v-if="editing && editor && !busy" :editor="editor">
      <button :aria-expanded="inserting" @click="inserting = !inserting">Sisipkan /</button>
    </Toolbar>
    <div v-if="inserting && editing && editor && !busy" class="tools" @keydown.esc="inserting = false">
      <button v-for="block in blocks" :key="block.type" @click="block.insert(editor); editor.commands.focus(); inserting = false">
        {{ block.label }}
      </button>
      <button @click="inserting = false">Batal</button>
    </div>
    <EditorContent :editor="editor" />
  </article>
</template>

<style>
.page-actions { display: flex; align-items: center; justify-content: space-between; color: var(--muted); }
.workspace .page-actions button { background: var(--accent); color: var(--paper); padding-inline: 1.25rem; }
.workspace input.page-title { margin: 1rem 0; font-size: 2rem; font-weight: 700; width: 100%; }
.tiptap { line-height: 1.75; min-height: 12rem; }
.tiptap[contenteditable=true] { padding: 1rem; border: 1px solid var(--line); border-radius: .6rem; }
.tiptap [data-callout], .tiptap blockquote { background: var(--tint); border-left: 4px solid var(--accent); padding: .4rem 1rem; margin: 1rem 0; }
.tiptap ul[data-type=taskList] { list-style: none; padding-left: .5rem; }
.tiptap ul[data-type=taskList] > li { display: flex; gap: .5rem; }
.tiptap li p { margin: 0; }
.tiptap table { width: 100%; border-collapse: collapse; table-layout: fixed; }
.tiptap :is(td, th) { padding: .5rem; border: 1px solid var(--muted); }
.tiptap :is(th,.selectedCell) { background: var(--tint); }
.tiptap pre { background: #172538; color: #edf5ff; padding: 1rem; overflow-x: auto; border-radius: .6rem; }
.tiptap pre .hljs-keyword { color: #cfb1ff; }
.tiptap pre :is(.hljs-string,.hljs-title) { color: #9ce5c8; }
.tiptap pre :is(.hljs-number,.hljs-literal) { color: #ffc99c; }
</style>
