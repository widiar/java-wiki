<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { Upload, Download, FolderPlus, RefreshCw, Folder, File, CornerLeftUp, Copy, Scissors, ClipboardPaste, Trash2, ArrowUp, ArrowDown } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import ContextMenu from './ContextMenu.vue'
import { api, request } from '../wiki/api'
import { EDIT_LIMIT } from './editor'
import { UPLOAD_LIMIT, columns, connectionPath, copyName, join, modifiedTime, parent, resizeColumn, resolvePath, sftpMessage, size, sortEntries, type SftpEntry, type SortKey } from './ssh'

const props = defineProps<{ connection: string; label: string; home: string }>()
const emit = defineEmits<{ edit: [entry: SftpEntry] }>()
const cwd = ref(props.home)
const entries = ref<SftpEntry[]>([])
const selected = ref<string>()
const busy = ref(false)
const status = ref('')
const error = ref('')
const picker = ref<HTMLInputElement>()
const naming = ref(false)
const folderName = ref('')
const overwrite = ref<{ dir: string; files: File[]; names: string[] }>()
const dropTarget = ref<string>()
const MOVE = 'application/x-dms-sftp-path'
/** Error whose message is already final (shown as-is instead of mapped through sftpMessage). */
class Partial extends Error {}
const list = ref<HTMLElement>()
const typedPath = ref(props.home)
const filter = ref('')
const filterBox = ref<HTMLInputElement>()
const sort = ref<{ by: SortKey; desc: boolean }>({ by: 'name', desc: false })
const visible = computed(() => {
  const text = filter.value.trim().toLowerCase()
  return sortEntries(entries.value, sort.value.by, sort.value.desc).filter(e => e.name.toLowerCase().includes(text))
})
watch(cwd, dir => { typedPath.value = dir; filter.value = '' })
// Only a visible entry can be acted on: a filtered-out selection must not be deleted by accident.
const chosen = computed(() => visible.value.find(e => e.path === selected.value))
const clipboard = ref<{ entry: SftpEntry; cut: boolean }>()
const removing = ref<SftpEntry>()

// Only the newest listing is shown: a slower, older one must not replace the folder the user opened last.
let listing = 0
async function load(dir = cwd.value) {
  const token = ++listing
  error.value = ''
  try {
    const result = await api<SftpEntry[]>(connectionPath(props.connection, 'files', dir))
    if (token !== listing) return
    const focused = list.value?.contains(document.activeElement)
    entries.value = result
    cwd.value = dir
    selected.value = undefined
    await nextTick()
    // The focused row may be gone; keep focus in the list so typing and shortcuts still work.
    if (focused && !list.value?.contains(document.activeElement)) list.value?.focus({ preventScroll: true })
  } catch (e) { if (token === listing) error.value = sftpMessage(e) }
}
watch(() => props.connection, () => load(props.home), { immediate: true })

/** Jumps to the typed directory; on failure the text stays so it can be corrected. */
async function jump() {
  await load(resolvePath(typedPath.value.trim(), cwd.value, props.home))
  if (!error.value) typedPath.value = cwd.value
}
/** Same key flips the direction; a new key starts at A-Z, largest or newest first. */
function sortBy(by: SortKey) {
  sort.value = { by, desc: sort.value.by === by ? !sort.value.desc : by !== 'name' }
}
const headers = [{ by: 'name', text: 'Name' }, { by: 'size', text: 'Size' }, { by: 'modified', text: 'Modified' }] as const
let dragFrom = 0
function columnGrab(event: PointerEvent) {
  const handle = event.currentTarget as HTMLElement
  handle.setPointerCapture(event.pointerId)
  // Starts from the visible width, which is below the stored one when the sidebar is narrow.
  dragFrom = handle.parentElement!.offsetWidth - event.clientX
}
function columnDrag(event: PointerEvent, column: keyof typeof columns) {
  if ((event.currentTarget as HTMLElement).hasPointerCapture(event.pointerId)) resizeColumn(column, dragFrom + event.clientX)
}
function clearFilter() {
  filter.value = ''
  list.value?.focus({ preventScroll: true })
}

const menu = ref<{ x: number; y: number; entry?: SftpEntry }>()
function openMenu(event: MouseEvent, entry?: SftpEntry) {
  if (entry) selected.value = entry.path
  menu.value = { x: event.clientX, y: event.clientY, entry }
}
function closeMenu() {
  menu.value = undefined
  list.value?.focus({ preventScroll: true })
}
/** Closes the menu first, so a dialog opened by the action returns focus to the list. */
function pick(action: () => void) {
  closeMenu()
  action()
}
function newFolder() {
  folderName.value = ''
  naming.value = true
}

/** Runs one file operation at a time with a status label, then refreshes the listing. */
async function run(label: string, action: () => Promise<unknown>) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  status.value = label
  try {
    await action()
    await load()
  } catch (e) { error.value = e instanceof Partial ? e.message : sftpMessage(e) }
  finally { busy.value = false; status.value = '' }
}

/**
 * Uploads files one by one into `dir`, asking first if any would overwrite a listed file.
 * A failed large upload warns that the remote file may be truncated.
 */
function upload(dir: string, files: File[], confirmed = false) {
  if (!files.length) return
  const large = files.find(f => f.size > UPLOAD_LIMIT)
  if (large) { error.value = large.name + ' is larger than 100 MB.'; return }
  // Only the listed folder is known; uploads into another folder overwrite without asking.
  const existing = dir === cwd.value ? files.filter(f => entries.value.some(e => e.name === f.name)).map(f => f.name) : []
  if (existing.length && !confirmed) { overwrite.value = { dir, files, names: existing }; return }
  overwrite.value = undefined
  run('Uploading…', async () => {
    for (const [i, file] of files.entries()) {
      status.value = 'Uploading ' + (i + 1) + '/' + files.length + ': ' + file.name
      try {
        await request(connectionPath(props.connection, 'file', join(dir, file.name)), 'PUT', file)
      } catch (e) {
        // Only bodies up to EDIT_LIMIT are received whole before writing; larger ones may be cut off.
        if (file.size > EDIT_LIMIT) throw new Partial(sftpMessage(e) + ' ' + file.name + ' on the server may be incomplete; upload it again.')
        throw e
      }
    }
  })
}
function picked() {
  upload(cwd.value, [...picker.value?.files ?? []])
  if (picker.value) picker.value.value = ''
}

function downloadUrl(path: string) {
  return '/api/' + connectionPath(props.connection, 'download', path)
}
function download(entry = chosen.value) {
  if (!entry || entry.dir) return
  const link = document.createElement('a')
  link.href = downloadUrl(entry.path)
  link.download = entry.name
  link.click()
}

function createFolder() {
  const name = folderName.value.trim()
  if (!name || name.includes('/')) return
  naming.value = false
  run('Creating folder…', () => api(connectionPath(props.connection, 'mkdir'), 'POST', { path: join(cwd.value, name) }))
}

function clip(cut: boolean) {
  if (chosen.value) clipboard.value = { entry: chosen.value, cut }
}
/**
 * Pastes the clipboard entry into the current folder. Cut = move (no-op in the same folder);
 * copy gets a free name such as "app copy.jar". A folder cannot go into itself.
 */
function paste() {
  const clip = clipboard.value
  if (!clip || busy.value) return
  const from = clip.entry.path
  if (clip.cut) {
    if (parent(from) === cwd.value) { clipboard.value = undefined; return }
    if (cwd.value === from || cwd.value.startsWith(from + '/')) { error.value = 'Cannot move a folder into itself.'; return }
    clipboard.value = undefined
    run('Moving…', () => api(connectionPath(props.connection, 'move'), 'POST', { from, to: join(cwd.value, clip.entry.name) }))
  } else {
    if (cwd.value === from || cwd.value.startsWith(from + '/')) { error.value = 'Cannot copy a folder into itself.'; return }
    const to = join(cwd.value, copyName(clip.entry.name, entries.value.map(e => e.name)))
    run('Copying…', () => api(connectionPath(props.connection, 'copy'), 'POST', { from, to }))
  }
}
function remove() {
  const entry = removing.value
  removing.value = undefined
  if (!entry) return
  if (clipboard.value?.entry.path === entry.path) clipboard.value = undefined
  run('Deleting…', () => api(connectionPath(props.connection, 'delete'), 'POST', { path: entry.path }))
}
function shortcut(event: KeyboardEvent) {
  // Typing in the list searches: the key press lands in the box that just got focus. Space still selects.
  if (event.key.length === 1 && event.key !== ' ' && !event.ctrlKey && !event.metaKey && !event.altKey) {
    filterBox.value?.focus()
    return
  }
  const key = event.key.toLowerCase()
  if (key === 'delete' && chosen.value) removing.value = chosen.value
  else if (!(event.ctrlKey || event.metaKey)) return
  else if (key === 'c') clip(false)
  else if (key === 'x') clip(true)
  else if (key === 'v') paste()
  else return
  event.preventDefault()
}

/** Opens a folder, edits a small file, or downloads a file too large for the editor. */
function open(entry: SftpEntry) {
  if (entry.dir) load(entry.path)
  else if (entry.size <= EDIT_LIMIT) emit('edit', entry)
  else download(entry)
}

function dragStart(event: DragEvent, entry: SftpEntry) {
  const data = event.dataTransfer!
  data.effectAllowed = 'copyMove'
  data.setData(MOVE, entry.path)
  // Chromium only: dragging a file out to the desktop downloads it.
  if (!entry.dir) data.setData('DownloadURL', 'application/octet-stream:' + entry.name + ':' + location.origin + downloadUrl(entry.path))
}
function dragOver(event: DragEvent, dir: string) {
  const types = event.dataTransfer?.types ?? []
  if (!types.includes('Files') && !types.includes(MOVE)) return
  event.preventDefault()
  dropTarget.value = dir
}
/** Drop on a folder: an entry dragged from the list is moved there; files from the desktop are uploaded. */
function drop(event: DragEvent, dir: string) {
  dropTarget.value = undefined
  const data = event.dataTransfer
  if (!data) return
  event.preventDefault()
  const from = data.getData(MOVE)
  if (from) {
    const to = join(dir, from.slice(from.lastIndexOf('/') + 1))
    if (parent(from) === dir.replace(/\/+$/, '') || to === from || dir.startsWith(from + '/')) return
    run('Moving…', () => api(connectionPath(props.connection, 'move'), 'POST', { from, to }))
  } else upload(dir, [...data.files])
}
</script>

<template>
  <section class="ssh-files" aria-label="Files" :style="{ '--name-width': columns.name + 'px', '--size-width': columns.size + 'px' }">
    <div class="files-head">
      <small>FILES · {{ label }}</small>
      <input v-model="typedPath" class="path" :title="cwd" aria-label="Current directory" spellcheck="false" autocomplete="off"
        @keydown.enter.prevent="jump" @keydown.esc="typedPath = cwd" @blur="typedPath = cwd" />
      <div class="tools">
        <button :disabled="busy" aria-label="Upload" title="Upload" @click="picker?.click()"><Upload :size="16" /></button>
        <button :disabled="busy || !chosen || chosen.dir" aria-label="Download" title="Download" @click="download()"><Download :size="16" /></button>
        <button :disabled="busy" aria-label="New folder" title="New folder" @click="newFolder"><FolderPlus :size="16" /></button>
        <button :disabled="busy" aria-label="Refresh" title="Refresh" @click="load()"><RefreshCw :size="16" /></button>
      </div>
      <div class="tools">
        <button :disabled="busy || !chosen" aria-label="Copy" title="Copy (Ctrl+C)" @click="clip(false)"><Copy :size="16" /></button>
        <button :disabled="busy || !chosen" aria-label="Cut" title="Cut (Ctrl+X)" @click="clip(true)"><Scissors :size="16" /></button>
        <button :disabled="busy || !clipboard" aria-label="Paste" :title="clipboard ? 'Paste ' + clipboard.entry.name + ' (Ctrl+V)' : 'Paste'" @click="paste"><ClipboardPaste :size="16" /></button>
        <button :disabled="busy || !chosen" aria-label="Delete" title="Delete (Del)" @click="removing = chosen"><Trash2 :size="16" /></button>
      </div>
      <input ref="picker" type="file" multiple hidden @change="picked" />
      <input ref="filterBox" v-model="filter" type="search" aria-label="Search this folder" placeholder="Search this folder" autocomplete="off"
        @keydown.esc.prevent="clearFilter" />
    </div>
    <p v-if="status" role="status" class="note">{{ status }}</p>
    <p v-if="error" role="alert" class="note error">{{ error }}</p>
    <div class="columns" role="group" aria-label="Sort by">
      <div v-for="{ by, text } in headers" :key="by" :class="by">
        <button :aria-pressed="sort.by === by" :title="text" @click="sortBy(by)">
          <span>{{ text }}</span>
          <component :is="sort.desc ? ArrowDown : ArrowUp" v-if="sort.by === by" :size="13" :aria-label="sort.desc ? 'descending' : 'ascending'" />
        </button>
        <div v-if="by !== 'modified'" role="separator" tabindex="0" class="resize-side" aria-orientation="vertical" :aria-label="text + ' column width'"
          :aria-valuenow="columns[by]" @keydown.left.prevent="resizeColumn(by, columns[by] - 8)" @keydown.right.prevent="resizeColumn(by, columns[by] + 8)"
          @pointerdown.prevent="columnGrab" @pointermove="columnDrag($event, by)" />
      </div>
    </div>
    <ul ref="list" class="list" tabindex="-1" aria-label="Folder contents" @contextmenu.prevent="openMenu($event)" :class="{ dropping: dropTarget === cwd }" @keydown="shortcut" @dragover="dragOver($event, cwd)"
      @dragleave.self="dropTarget = undefined" @drop="drop($event, cwd)">
      <li v-if="cwd !== '/'">
        <button class="row dir" :class="{ dropping: dropTarget === parent(cwd) }" @click="load(parent(cwd))"
          @dragover.stop="dragOver($event, parent(cwd))" @drop.stop="drop($event, parent(cwd))">
          <span class="name"><CornerLeftUp :size="15" aria-hidden="true" /><span>../</span></span>
        </button>
      </li>
      <li v-for="entry in visible" :key="entry.path">
        <button class="row" :title="entry.name" :class="{ dir: entry.dir, dropping: dropTarget === entry.path, cut: clipboard?.cut && clipboard.entry.path === entry.path }" draggable="true"
          :aria-pressed="selected === entry.path" @click="selected = entry.path" @dblclick="open(entry)"
          @contextmenu.prevent.stop="openMenu($event, entry)" @keydown.enter.prevent="open(entry)" @dragstart="dragStart($event, entry)"
          @dragover.stop="dragOver($event, entry.dir ? entry.path : cwd)"
          @drop.stop="drop($event, entry.dir ? entry.path : cwd)">
          <span class="name">
            <component :is="entry.dir ? Folder : File" :size="15" aria-hidden="true" />
            <span>{{ entry.name }}{{ entry.dir ? '/' : '' }}</span>
          </span>
          <small class="size">{{ entry.dir ? '–' : size(entry.size) }}</small>
          <small :title="modifiedTime(entry.modified)">{{ modifiedTime(entry.modified) }}</small>
        </button>
      </li>
      <li v-if="!entries.length && !error" class="empty">Empty folder. Drop files here to upload.</li>
      <li v-else-if="!visible.length && entries.length" class="empty">No file or folder here matches “{{ filter.trim() }}”.</li>
    </ul>
    <ContextMenu v-if="menu" :aria-label="menu.entry ? 'Actions for ' + menu.entry.name : 'Folder actions'" :x="menu.x" :y="menu.y"
      @cancel="closeMenu" @close="menu = undefined">
      <template v-if="menu.entry">
        <button type="button" :disabled="busy || !chosen" @click="pick(() => clip(false))"><Copy :size="16" aria-hidden="true" />Copy</button>
        <button type="button" :disabled="busy || !chosen" @click="pick(() => clip(true))"><Scissors :size="16" aria-hidden="true" />Cut</button>
        <button type="button" :disabled="busy || !chosen || chosen.dir" @click="pick(download)"><Download :size="16" aria-hidden="true" />Download</button>
        <button type="button" :disabled="busy || !chosen" @click="pick(() => { removing = chosen })"><Trash2 :size="16" aria-hidden="true" />Delete</button>
      </template>
      <template v-else>
        <button type="button" :disabled="busy || !clipboard" @click="pick(paste)"><ClipboardPaste :size="16" aria-hidden="true" />Paste</button>
        <button type="button" :disabled="busy" @click="pick(() => picker?.click())"><Upload :size="16" aria-hidden="true" />Upload</button>
        <button type="button" :disabled="busy" @click="pick(newFolder)"><FolderPlus :size="16" aria-hidden="true" />New folder</button>
      </template>
    </ContextMenu>
    <Modal v-if="naming" :icon="FolderPlus" title="New folder" @cancel="naming = false">
      <form @submit.prevent="createFolder">
        <input v-model="folderName" autofocus aria-label="Folder name" placeholder="Folder name" maxlength="255" pattern="[^/]+" required />
        <div class="dms-actions">
          <button type="button" @click="naming = false">Cancel</button>
          <button class="primary" type="submit" :disabled="!folderName.trim()"><FolderPlus :size="16" aria-hidden="true" />Create</button>
        </div>
      </form>
    </Modal>
    <Modal v-if="removing" :icon="Trash2" title="Delete permanently?" @cancel="removing = undefined">
      <p><code>{{ removing.path }}</code></p>
      <p v-if="removing.dir">The folder and everything inside it will be deleted from the server. This cannot be undone.</p>
      <p v-else>The file will be deleted from the server. This cannot be undone.</p>
      <div class="dms-actions">
        <button autofocus @click="removing = undefined">Cancel</button>
        <button class="primary" @click="remove"><Trash2 :size="16" aria-hidden="true" />Delete</button>
      </div>
    </Modal>
    <Modal v-if="overwrite" :icon="Upload" title="Replace existing files?" @cancel="overwrite = undefined">
      <p>These files already exist in {{ overwrite.dir }} and will be replaced:</p>
      <ul><li v-for="name in overwrite.names" :key="name"><code>{{ name }}</code></li></ul>
      <div class="dms-actions">
        <button autofocus @click="overwrite = undefined">Cancel</button>
        <button class="primary" @click="upload(overwrite.dir, overwrite.files, true)"><Upload :size="16" aria-hidden="true" />Replace</button>
      </div>
    </Modal>
  </section>
</template>

<style scoped>
.ssh-files { display: flex; flex-direction: column; min-height: 0; flex: 1; }
.files-head { display: grid; gap: .3rem; padding: .8rem .8rem .5rem; border-bottom: 1px solid var(--line); }
.files-head small { color: var(--muted); letter-spacing: .06em; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.files-head input { width: 100%; min-width: 0; box-sizing: border-box; margin: 0; padding: .35rem .5rem; font-size: .82rem; }
.files-head .path { font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; text-overflow: ellipsis; }
/* Name and size grow to their set width first; modified gets what is left and is cut off first. */
.columns, .workspace .row { display: grid; grid-template-columns: minmax(80px, var(--name-width)) minmax(40px, var(--size-width)) minmax(0, 1fr); gap: .5rem; align-items: center; }
/* Side padding = list border + list padding + row padding; the gutter matches the list's scrollbar. */
.columns { flex: none; padding: .2rem calc(.9rem + 2px); border-bottom: 1px solid var(--line); overflow: hidden; scrollbar-gutter: stable; }
.columns > div { position: relative; min-width: 0; display: flex; }
.columns > .size { justify-content: end; }
.workspace .columns button { min-width: 0; gap: .15rem; padding: .2rem 0; font-size: .78rem; color: var(--muted); }
.workspace .columns button[aria-pressed=true] { color: var(--accent); }
.columns button svg { flex: none; }
.columns button span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.columns .resize-side:not(:hover, :focus-visible, :active) { background: linear-gradient(var(--line), var(--line)) center / 1px 70% no-repeat; }
.tools { display: flex; gap: .3rem; }
.workspace .tools button { border: 1px solid var(--line); padding: .35rem .5rem; }
.note { margin: .4rem .8rem 0; font-size: .82rem; color: var(--muted); }
.note.error { color: #c43c3c; }
.list { list-style: none; margin: 0; padding: .4rem .4rem 3rem; outline: 0; overflow: auto; scrollbar-gutter: stable; flex: 1; border: 2px dashed transparent; }
.list.dropping { border-color: var(--accent); }
.workspace .row { width: 100%; text-align: left; padding: .35rem .5rem;
  font: .82rem ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; }
.row .name { display: flex; align-items: center; gap: .5rem; min-width: 0; }
.row .name svg { flex: none; }
.row .name span, .row small { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.row small { color: var(--muted); }
.row .size { text-align: right; }
.row.dir { color: var(--accent); }
.workspace .row[aria-pressed=true], .workspace .row.dropping { background: var(--tint); }
.row.dropping { outline: 1px dashed var(--accent); }
.row.cut { opacity: .5; }
.empty { padding: .8rem; color: var(--muted); font-size: .85rem; }
</style>
