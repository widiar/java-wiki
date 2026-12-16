<script setup lang="ts">
import { computed, ref, watch, onMounted, onUnmounted } from 'vue'
import { EditorContent, useEditor } from '@tiptap/vue-3'
import { blocks } from '../editor/blocks'
import { draftFiles } from '../editor/images'
import DiagramDialog from '../diagram/DiagramDialog.vue'
import Modal from '../../shared/Modal.vue'
import ImportDialog from '../cinematic-flow/converter/ImportDialog.vue'
import GraphEditor from '../cinematic-flow/GraphEditor.vue'
import type { Conversion } from '../cinematic-flow/converter/mapCells'
import GraphLibrary from '../cinematic-flow/GraphLibrary.vue'
import TeamsDialog from '../teams-link/TeamsDialog.vue'
import ToolbarButton from '../editor/ToolbarButton.vue'
import { documentExtensions, insertionActions } from '../editor/document'
import Toolbar from '../editor/Toolbar.vue'
import { api, message } from './api'

export type WikiPage = { id: number; title: string; content: string; author: string; modified: string; visibility?: 'PRIVATE' | 'PUBLIC' }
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
const visibility = ref(props.page.visibility ?? 'PRIVATE')
watch(visibility, () => { dirty.value = true })
const title = ref(props.page.title)
watch(title, () => { dirty.value = true })
const error = ref('')
const inserting = ref(false)
const diagram = ref<{ xml: string; pos?: number }>()
function saveDiagram(xml: string, file: File) {
  const pos = diagram.value?.pos
  const node = { type: 'diagram', attrs: { xml, id: images.add(file) } }
  if (pos === undefined) editor.value?.commands.insertContent(node)
  else editor.value?.commands.insertContentAt({ from: pos, to: pos + 1 }, node)
  diagram.value = undefined
}
const teams = ref<{ url: string; label: string; pos?: number }>()
function openTeams() {
  inserting.value = false
  teams.value = { url: '', label: '' }
}
function saveTeams(url: string, label: string) {
  const pos = teams.value?.pos
  const node = { type: 'teamsLink', attrs: { url, label } }
  if (pos === undefined) editor.value?.commands.insertContent(node)
  else editor.value?.commands.insertContentAt({ from: pos, to: pos + 1 }, node)
  teams.value = undefined
}
const images = draftFiles()
onUnmounted(images.clear)
function insert(files?: FileList | null, pos?: number) {
  if (!files?.length || !editing.value || busy.value) return false
  try {
    const nodes = Array.from(files, file => ({ type: 'image', attrs: { id: images.add(file) } }))
    const chain = editor.value?.chain().focus()
    if (pos === undefined) chain?.insertContent(nodes).run()
    else chain?.insertContentAt(pos, nodes).run()
    error.value = ''
  } catch (e) { error.value = (e as Error).message }
  return true
}
const picking = ref(false)
function insertGraph(id: number) {
  picking.value = false
  editor.value?.chain().focus().insertContent({ type: 'graph', attrs: { id } }).run()
}
const actions = insertionActions({
  graph: () => { inserting.value = false; picking.value = true },
  teams: openTeams,
  diagram: () => { diagram.value = { xml: '' }; inserting.value = false },
})
const editor = useEditor({
  extensions: documentExtensions(images),
  editorProps: {
    handlePaste: (_, event) => insert(event.clipboardData?.files),
    handleDrop: (view, event) => insert(event.dataTransfer?.files,
      view.posAtCoords({ left: event.clientX, top: event.clientY })?.pos),
    handleClickOn(view, _, node, pos, event) {
      if (view.editable && node.type.name === 'diagram') {
        diagram.value = { xml: node.attrs.xml, pos }
        return true
      }
      if (view.editable && node.type.name === 'teamsLink') {
        event.preventDefault()
        teams.value = { url: node.attrs.url, label: node.attrs.label, pos }
        return true
      }
      return false
    },
    handleKeyDown(view, event) {
      if (inserting.value && event.key === 'Escape') {
        inserting.value = false
        return true
      }
      if (inserting.value && event.key === 's' && view.state.selection.$from.parent.textContent === 'team') {
        editor.value?.commands.deleteRange({ from: view.state.selection.from - 4, to: view.state.selection.from })
        openTeams()
        return true
      }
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
  onContentError: () => { error.value = 'Unrecognized page content. Editing is disabled.' },
})

const source = ref<{ xml: string; pos: number }>()
const conversion = ref<Conversion>()
const convertedId = ref<number>()
function insertConverted() {
  const original = source.value
  const instance = editor.value
  if (!original || !instance || !convertedId.value) return
  const block = instance.state.doc.nodeAt(original.pos)
  if (block?.type.name !== 'diagram' || block.attrs.xml !== original.xml ||
      !instance.commands.insertContentAt(original.pos + block.nodeSize, { type: 'graph', attrs: { id: convertedId.value } })) {
    error.value = 'Source changed. Choose the saved graph from the toolbar.'
  }
  cancelConversion()
}
const diagrams = computed(() => {
  const result: { xml: string; pos: number }[] = []
  editor.value?.state.doc.descendants((node, pos) => {
    if (node.type.name === 'diagram') result.push({ xml: node.attrs.xml, pos })
  })
  return result
})
function cancelConversion() {
  convertedId.value = undefined
  conversion.value = undefined
  source.value = undefined
}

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
    const saved = await api<WikiPage>('pages/' + props.page.id, 'PUT', images.prepare({
      title: title.value, visibility: visibility.value, modified: props.page.modified, content: editor.value.getJSON(),
    }))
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
      <span v-if="dirty" role="status">{{ busy ? "Saving…" : "Unsaved changes" }}</span>
      <small>By {{ page.author }}</small>
      <select v-if="editing" v-model="visibility" :disabled="busy" aria-label="Visibility">
        <option value="PRIVATE">Private</option><option value="PUBLIC">Public</option>
      </select>
      <small v-else>{{ visibility === 'PUBLIC' ? 'Public' : 'Private' }}</small>
      <button v-if="!editing" :disabled="!!error" @click="edit">Edit</button>
      <button v-else data-save :disabled="busy || !title.trim()" @click="save">Save</button>
    </div>
    <p v-if="error" role="alert">{{ error }}</p>
    <input v-if="editing" v-model="title" :disabled="busy" class="page-title" aria-label="Title" maxlength="240" />
    <h1 v-else>{{ page.title }}</h1>
    <Toolbar v-if="editing && editor && !busy" :editor="editor" @pick="insert">
      <template #actions>
        <ToolbarButton v-for="action in actions" :key="action.label" :label="action.label" :icon="action.icon" @click="action.run" />
      </template>
      <button :aria-expanded="inserting" @click="inserting = !inserting">Insert /</button>
    </Toolbar>
    <div v-if="inserting && editing && editor && !busy" class="tools" @keydown.esc="inserting = false">
      <button v-for="block in blocks" :key="block.type" @click="block.insert(editor); editor.commands.focus(); inserting = false">
        {{ block.label }}
      </button>
      <button v-for="action in actions" :key="action.label" @click="action.run">{{ action.label }}</button>
      <button @click="inserting = false">Cancel</button>
    </div>
    <DiagramDialog v-if="diagram" :xml="diagram.xml" @save="saveDiagram" @cancel="diagram = undefined" />
    <GraphLibrary v-if="picking" picking @pick="insertGraph" @close="picking = false" />
    <TeamsDialog v-if="teams" :initial="teams" @save="saveTeams" @cancel="teams = undefined" />
    <div v-if="editing && !busy && diagrams.length" class="tools">
      <button v-for="(item, index) in diagrams" :key="item.pos" data-convert @click="source = item">
        Convert to Cinematic Flow<span v-if="diagrams.length > 1"> · Diagram {{ index + 1 }}</span>
      </button>
    </div>
    <ImportDialog v-if="source && !conversion" :xml="source.xml" @close="cancelConversion" @ready="conversion = $event" />
    <GraphEditor v-if="conversion && !convertedId" :conversion="conversion" @close="cancelConversion" @saved="convertedId = $event.id" />
    <Modal v-if="convertedId" title="Insert saved graph?" @cancel="cancelConversion">
      <p>The graph is saved in Cinematic Flow. Add it after the source diagram in this draft?</p>
      <div class="dms-actions">
        <button @click="cancelConversion">Keep graph only</button>
        <button class="primary" @click="insertConverted">Insert graph</button>
      </div>
    </Modal>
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
.tiptap img { max-width: 100%; height: auto; }
.tiptap figure { margin: 1rem 0; text-align: center; }
.tiptap figure img { background: white; }
.tiptap[contenteditable=true] figure { cursor: pointer; border: 1px dashed var(--muted); }
</style>
