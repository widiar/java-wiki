<script setup lang="ts">
import { activateBlur } from '../editor/blur'
import InfrastructureDialog from '../editor/InfrastructureDialog.vue'
import type { InfrastructureData } from '../editor/infrastructure'
import LinkCardDialog from '../editor/LinkCardDialog.vue'
import { insertCard, type CardData } from '../editor/linkCard'
import ExcelDialog from "../editor/ExcelDialog.vue"
import { FileSpreadsheet } from "@lucide/vue"
import TableGaps from "../editor/TableGaps.vue"
import { computed, nextTick, ref, watch, onMounted, onUnmounted } from 'vue'
import { EditorContent, useEditor } from '@tiptap/vue-3'
import { blocks } from '../editor/blocks'
import { filterCommands, slashQuery } from '../editor/slash'
import { Pilcrow, Heading1, Heading2, Heading3, ImagePlus, Pencil, FolderInput, Trash2, Save, Globe, Lock } from '@lucide/vue'
import type { Editor } from '@tiptap/vue-3'
import { draftFiles } from '../editor/images'
import type { ExportedPage } from '../diagram/pages'
import DiagramDialog from '../diagram/DiagramDialog.vue'
import ExcalidrawDialog from '../excalidraw/ExcalidrawDialog.vue'
import Modal from '../../shared/Modal.vue'
import ImportDialog from '../cinematic-flow/converter/ImportDialog.vue'
import type { SavedGraph } from '../cinematic-flow/graphModel'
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
const emit = defineEmits<{ saved: [page: WikiPage]; dirty: [value: boolean]; move: []; delete: [] }>()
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
const excel = ref(false)
const visibility = ref(props.page.visibility ?? 'PRIVATE')
watch(visibility, () => { dirty.value = true })
const title = ref(props.page.title)
watch(title, () => { dirty.value = true })
const error = ref('')
const diagram = ref<{ xml: string; pos?: number }>()
/** Inserts a new draw.io block or replaces the one being edited; each page preview becomes a draft image. */
function saveDiagram(xml: string, files: ExportedPage[]) {
  const pos = diagram.value?.pos
  const pages = files.map(({ name, file }) => ({ name, id: images.add(file, true) }))
  const node = { type: 'diagram', attrs: { xml, id: pages[0].id, pages: pages.length > 1 ? pages : null } }
  if (pos === undefined) editor.value?.commands.insertContent(node)
  else editor.value?.commands.insertContentAt({ from: pos, to: pos + 1 }, node)
  diagram.value = undefined
}
const drawing = ref<{ scene: string; pos?: number }>()
function saveDrawing(scene: string, file: File) {
  const pos = drawing.value?.pos
  const node = { type: 'excalidraw', attrs: { scene, id: images.add(file, true) } }
  if (pos === undefined) editor.value?.commands.insertContent(node)
  else editor.value?.commands.insertContentAt({ from: pos, to: pos + 1 }, node)
  drawing.value = undefined
}
const teams = ref<{ url: string; label: string; pos?: number }>()
function openTeams() {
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
const card = ref<{ initial?: CardData; pos?: number }>()
/** Inserts a new link card, or updates the card at `pos` if it is still there after the dialog closed. */
async function saveCard(attrs: CardData) {
  const pos = card.value?.pos
  card.value = undefined
  await nextTick()
  const instance = editor.value
  if (!instance) return
  if (pos !== undefined) {
    instance.chain().focus().command(({ tr }) => {
      if (tr.doc.nodeAt(pos)?.type.name !== 'linkCard') return false
      tr.setNodeMarkup(pos, undefined, attrs)
      return true
    }).run()
  } else {
    insertCard(instance, attrs)
  }
}
const infrastructure = ref(false)
async function insertInfrastructure(attrs: InfrastructureData) {
  infrastructure.value = false
  await nextTick()
  editor.value?.chain().focus().insertContent({ type: 'infrastructure', attrs }).run()
}
const actions = insertionActions({
  infrastructure: () => { infrastructure.value = true },
  card: () => { card.value = {} },
  graph: () => { picking.value = true },
  teams: openTeams,
  diagram: () => { diagram.value = { xml: '' } },
  excalidraw: () => { drawing.value = { scene: '' } },
})
const picker = ref<HTMLInputElement>()
const headings = [Heading1, Heading2, Heading3] as const
const commands = [
  { label: 'Paragraph', icon: Pilcrow, run: (e: Editor) => e.chain().focus().setParagraph().run() },
  ...headings.map((icon, i) => ({ label: 'Heading ' + (i + 1), icon,
    run: (e: Editor) => e.chain().focus().setHeading({ level: (i + 1) as 1 | 2 | 3 }).run() })),
  ...blocks.map(b => ({ label: b.label, icon: b.icon, run: (e: Editor) => { b.insert(e); e.commands.focus() } })),
  { label: 'Image', icon: ImagePlus, run: () => picker.value?.click() },
  ...actions.map(a => ({ label: a.label, icon: a.icon, run: a.run })),
]
const slash = ref<{ from: number; to: number; query: string; left: number; top: number }>()
const slashIndex = ref(0)
let dismissed: number | undefined
const matches = computed(() => slash.value ? filterCommands(commands, slash.value.query) : [])
/**
 * Opens, updates or closes the "/" command menu for the text before the cursor.
 * A menu dismissed with Escape stays closed until the "/" it belonged to is gone.
 */
function updateSlash() {
  const instance = editor.value
  const found = instance?.isEditable && !busy.value ? slashQuery(instance.state) : null
  if (!found) dismissed = undefined
  if (!found || found.from === dismissed) { slash.value = undefined; return }
  if (slash.value?.query !== found.query) slashIndex.value = 0
  let left = 0, top = 0
  try { ({ left, bottom: top } = instance!.view.coordsAtPos(found.from)) } catch { /* no layout (tests) */ }
  slash.value = { ...found, left, top }
}
/** Removes the typed "/query" and runs the chosen command. */
function runSlash(index: number) {
  const item = matches.value[index]
  const range = slash.value
  if (!item || !range || !editor.value) return
  editor.value.chain().focus().deleteRange(range).run()
  slash.value = undefined
  item.run(editor.value)
}
onMounted(() => window.addEventListener('scroll', updateSlash, true))
onUnmounted(() => window.removeEventListener('scroll', updateSlash, true))
const editingGraph = ref<SavedGraph>()
const updatedGraphs = ref(new Map<number, SavedGraph>())
function graphSaved(graph: SavedGraph) {
  updatedGraphs.value.set(graph.id, graph)
  editingGraph.value = undefined
}

const editor = useEditor({
  extensions: documentExtensions(images, false, {
    enabled: () => editing.value && !busy.value,
    edit: graph => { editingGraph.value = graph },
    updated: id => updatedGraphs.value.get(id),
  }, {
    enabled: () => editing.value && !busy.value,
    edit: (initial, pos) => { card.value = { initial, pos } },
  }),
  editorProps: {
    handlePaste: (_, event) => insert(event.clipboardData?.files),
    handleDrop: (view, event) => insert(event.dataTransfer?.files,
      view.posAtCoords({ left: event.clientX, top: event.clientY })?.pos),
    handleClickOn(view, _, node, pos, event) {
      if (view.editable && node.type.name === 'diagram') {
        diagram.value = { xml: node.attrs.xml, pos }
        return true
      }
      if (view.editable && node.type.name === 'excalidraw') {
        drawing.value = { scene: node.attrs.scene, pos }
        return true
      }
      if (view.editable && node.type.name === 'teamsLink') {
        event.preventDefault()
        teams.value = { url: node.attrs.url, label: node.attrs.label, pos }
        return true
      }
      return false
    },
    // Keyboard control of the slash menu; other keys go to the editor.
    handleKeyDown(_, event) {
      if (!slash.value) return false
      const count = matches.value.length
      if (event.key === 'Escape') {
        dismissed = slash.value.from
        slash.value = undefined
      } else if (count && (event.key === 'ArrowDown' || event.key === 'ArrowUp')) {
        slashIndex.value = (slashIndex.value + (event.key === 'ArrowDown' ? 1 : count - 1)) % count
      } else if (count && (event.key === 'Enter' || event.key === 'Tab')) {
        runSlash(slashIndex.value)
      } else return false
      return true
    },
  },
  content: JSON.parse(props.page.content),
  editable: false,
  onUpdate: () => {
    if (!editing.value) return
    dirty.value = true
    updateSlash()
  },
  onSelectionUpdate: updateSlash,
  onBlur: () => { slash.value = undefined },
  enableContentCheck: true,
  onContentError: () => { error.value = 'Unrecognized page content. Editing is disabled.' },
})

const source = ref<{ xml: string; pos: number }>()
const conversion = ref<Conversion>()
const convertedId = ref<number>()
/**
 * Inserts the graph converted from a draw.io block right after that block, unless the block was
 * changed or removed while the converter dialog was open.
 */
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

/** Enters edit mode; revealed blurred text is hidden again first. */
function edit() {
  for (const mark of editor.value?.view.dom.querySelectorAll('[data-blur][data-visible]') ?? []) {
    mark.removeAttribute('data-visible')
    mark.setAttribute('aria-label', 'Reveal hidden text')
  }
  editing.value = true
  editor.value?.setEditable(true, false)
  // Replace local reader projections with editable cells from the original document.
  if (editor.value?.view.dom.querySelector('.reader-table')) editor.value.createNodeViews()
}

const publishing = ref(false)
const isPublic = computed(() => visibility.value === 'PUBLIC')
function toggleVisibility() {
  if (editing.value) visibility.value = isPublic.value ? 'PRIVATE' : 'PUBLIC'
  else publishing.value = true
}
/** Toggles PUBLIC/PRIVATE outside edit mode by saving right away; rolls back if the save fails. */
async function publish() {
  visibility.value = isPublic.value ? 'PRIVATE' : 'PUBLIC'
  if (!await save()) {
    visibility.value = props.page.visibility ?? 'PRIVATE'
    await nextTick()
    dirty.value = false
  }
  publishing.value = false
}

/**
 * Saves title, visibility and content with any new images (multipart). The editor is read-only
 * while the request runs; on failure it returns to its previous mode and the error is shown.
 */
async function save() {
  if (!editor.value || busy.value) return false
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
    return true
  } catch (e) {
    error.value = message(e)
    editor.value?.setEditable(editing.value, false)
    return false
  } finally { busy.value = false }
}
</script>

<template>
  <article @click.capture="activateBlur($event)" @keydown.capture="activateBlur($event)">
    <div class="page-actions">
      <span v-if="dirty" role="status">{{ busy ? "Saving…" : "Unsaved changes" }}</span>
      <small v-if="page.author">Last edited by {{ page.author }}</small>
      <span class="visibility-state" :class="{ public: isPublic }">
        <component :is="isPublic ? Globe : Lock" :size="14" aria-hidden="true" />{{ isPublic ? 'Public' : 'Private' }}{{ editing && isPublic !== (page.visibility === 'PUBLIC') ? ' (unsaved)' : '' }}
      </span>
      <button v-if="editor && (editing || !error)" :disabled="busy" @click="excel = true"><FileSpreadsheet :size="16" aria-hidden="true" />Excel</button>
      <button v-if="page.id !== 0" data-visibility :disabled="busy || (!editing && !!error)" @click="toggleVisibility">
        <component :is="isPublic ? Lock : Globe" :size="16" aria-hidden="true" />{{ isPublic ? 'Make private' : 'Publish to public' }}
      </button>
    </div>
    <div class="page-fab" role="toolbar" aria-label="Page actions">
      <template v-if="!editing">
        <button data-edit class="primary" :disabled="!!error" @click="edit"><Pencil :size="16" aria-hidden="true" />Edit</button>
        <button v-if="page.id !== 0" @click="emit('move')"><FolderInput :size="16" aria-hidden="true" />Move</button>
        <button v-if="page.id !== 0" class="danger" @click="emit('delete')"><Trash2 :size="16" aria-hidden="true" />Delete</button>
      </template>
      <button v-else data-save class="primary" :disabled="busy || !title.trim()" @click="save"><Save :size="16" aria-hidden="true" />Save</button>
    </div>
    <ExcelDialog v-if="excel && editor" :editor="editor" :title="title" :editing="editing" @close="excel = false" />
    <Modal v-if="publishing" :icon="isPublic ? Lock : Globe" :title="isPublic ? 'Make this page private?' : 'Publish this page?'" :busy="busy" @cancel="publishing = false">
      <p>{{ isPublic ? 'Guests will no longer see this page or its images.' : 'Anyone with access to the application, including guests, will be able to read this page and its images.' }}</p>
      <div class="dms-actions">
        <button autofocus :disabled="busy" @click="publishing = false">Cancel</button>
        <button class="primary" data-confirm-visibility :disabled="busy" @click="publish">{{ isPublic ? 'Make private' : 'Publish' }}</button>
      </div>
    </Modal>
    <p v-if="error" role="alert">{{ error }}</p>
    <input v-if="editing" v-model="title" :disabled="busy" class="page-title" aria-label="Title" maxlength="240" />
    <h1 v-else>{{ page.title }}</h1>
    <Toolbar v-if="editing && editor && !busy" :editor="editor" @pick="insert">
      <template #actions>
        <ToolbarButton v-for="action in actions" :key="action.label" :label="action.label" :icon="action.icon" @click="action.run" />
      </template>
    </Toolbar>
    <input ref="picker" type="file" hidden accept="image/png,image/webp,image/jpeg" multiple
      @change="insert(picker?.files); picker!.value = ''" />
    <ul v-if="editing && slash && matches.length" class="slash-menu" role="listbox" aria-label="Insert block"
      :style="{ left: slash.left + 'px', top: slash.top + 4 + 'px' }">
      <li v-for="(item, i) in matches" :key="item.label" role="option" :aria-selected="i === slashIndex"
        @pointerenter="slashIndex = i" @mousedown.prevent="runSlash(i)">
        <component :is="item.icon" :size="16" aria-hidden="true" />{{ item.label }}
      </li>
    </ul>
    <DiagramDialog v-if="diagram" :xml="diagram.xml" @save="saveDiagram" @cancel="diagram = undefined" />
    <ExcalidrawDialog v-if="drawing" :scene="drawing.scene" @save="saveDrawing" @cancel="drawing = undefined" />
    <GraphEditor v-if="editingGraph" :initial="editingGraph" @saved="graphSaved" @close="editingGraph = undefined" />
    <GraphLibrary v-if="picking" picking :diagrams="diagrams" @convert="picking = false; source = diagrams[$event]" @pick="insertGraph" @close="picking = false" />
    <InfrastructureDialog v-if="infrastructure" @save="insertInfrastructure" @cancel="infrastructure = false" />
    <LinkCardDialog v-if="card" :initial="card.initial" @save="saveCard" @cancel="card = undefined" />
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
    <TableGaps :editor="editor" :enabled="editing && !busy"><EditorContent :editor="editor" /></TableGaps>
  </article>
</template>

<style>
.slash-menu { position: fixed; z-index: 40; margin: 0; padding: .3rem; list-style: none; width: 14rem; max-height: 18rem; overflow-y: auto;
  background: var(--paper); color: var(--ink); border: 1px solid var(--line); border-radius: .6rem; box-shadow: 0 .75rem 2rem #06153d26; }
.slash-menu li { display: flex; align-items: center; gap: .6rem; padding: .45rem .6rem; border-radius: .4rem; cursor: pointer; }
.slash-menu li[aria-selected=true] { background: var(--tint); color: var(--accent); }
.page-actions { display: flex; align-items: center; gap: 1rem; flex-wrap: wrap; color: var(--muted); }
.page-actions [role=status] { margin-right: auto; }
.page-actions small { margin-right: auto; }
.visibility-state { display: inline-flex; align-items: center; gap: .3rem; font-size: .85rem; padding: .2rem .6rem; border-radius: 999px; background: var(--panel); }
.visibility-state.public { background: var(--tint); color: var(--accent); }
.workspace .page-actions [data-visibility] { border: 1px solid var(--accent); color: var(--accent); padding-inline: .9rem; border-radius: 999px; }
.page-fab { position: fixed; z-index: 20; right: 1.5rem; bottom: 1.5rem; display: flex; gap: .35rem; padding: .35rem;
  background: var(--paper); border: 1px solid var(--line); border-radius: 999px; box-shadow: 0 .75rem 2rem #06153d2e; }
.workspace .page-fab button { border-radius: 999px; padding: .55rem 1rem; }
.workspace .page-fab button.primary { background: var(--accent); color: var(--paper); }
.workspace .page-fab button.danger:hover { background: #fde4e4; color: #a42321; }
.workspace input.page-title { margin: 1rem 0; font-size: 2rem; font-weight: 700; width: 100%; }
.tiptap { line-height: 1.75; min-height: 12rem; }
.tiptap[contenteditable=true] { padding: 1rem; border: 1px solid var(--line); border-radius: .6rem; }
.tiptap [data-callout], .tiptap blockquote { background: var(--tint); border-left: 4px solid var(--accent); padding: .4rem 1rem; margin: 1rem 0; }
.tiptap [data-blur] { border-radius: .2em; cursor: pointer; }
.tiptap[contenteditable=false] [data-blur] { padding: .1em .35em; box-decoration-break: clone; }
/* Use a matched foreground and surface even when pasted text has an inline color. */
.tiptap[contenteditable=false] [data-blur][data-visible] {
  color: var(--ink);
  background: var(--paper);
  text-shadow: none;
}
.tiptap[contenteditable=false] [data-blur][data-visible] * {
  color: inherit !important;
  background: transparent !important;
  text-shadow: none;
}
/* Blur the glyphs only, keeping the clickable area visible even for guest placeholders. */
.tiptap[contenteditable=false] [data-blur]:not([data-visible]) {
  background: var(--tint);
  box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--accent) 35%, transparent);
  user-select: none;
  color: transparent;
  text-shadow: 0 0 .5em var(--ink), 0 0 .5em var(--ink), 0 0 .5em var(--ink);
}
.tiptap[contenteditable=false] [data-blur]:not([data-visible]) * {
  /* Formatted text can have an inline color or highlight. */
  color: transparent !important;
  background: transparent !important;
  text-shadow: inherit;
  pointer-events: none;
}
.tiptap[contenteditable=true] [data-blur] { cursor: text; background: #8883; border-bottom: 1px dashed currentColor; }
.tiptap ul[data-type=taskList] { list-style: none; padding-left: .5rem; }
.tiptap ul[data-type=taskList] > li { display: flex; gap: .5rem; }
.tiptap li p { margin: 0; }
.tiptap .tableWrapper { overflow-x: auto; }
.tiptap :is(td, th) { overflow-wrap: anywhere; }
.tiptap :is(td, th) > p { margin: 0; }
.tiptap table { width: 100%; border-collapse: collapse; table-layout: fixed; }
.tiptap :is(td, th) { padding: .5rem; border: 1px solid var(--table-border, var(--muted)); background: var(--table-body, transparent); color: var(--body-ink, inherit); }
.tiptap th, .tiptap table:is([data-table-header], [data-table-body]) > tbody > tr:first-child > td { background: var(--table-header, var(--tint)); color: var(--header-ink, var(--ink)); }
.tiptap .selectedCell { outline: 2px solid var(--accent); outline-offset: -2px; box-shadow: inset 0 0 0 3px var(--paper); }
.tiptap pre { background: #172538; color: #edf5ff; padding: 1rem; overflow-x: auto; border-radius: .6rem; }
.tiptap pre .hljs-keyword { color: #cfb1ff; }
.tiptap pre :is(.hljs-string,.hljs-title) { color: #9ce5c8; }
.tiptap pre :is(.hljs-number,.hljs-literal) { color: #ffc99c; }
.tiptap img { max-width: 100%; height: auto; }
.tiptap figure { margin: 1rem 0; text-align: center; }
.tiptap figure img { background: white; }
.tiptap[contenteditable=true] figure { cursor: pointer; border: 1px dashed var(--muted); }
</style>
