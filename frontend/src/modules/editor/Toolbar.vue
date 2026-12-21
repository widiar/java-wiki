<script setup lang="ts">
import CellColorsDialog from './CellColorsDialog.vue'
import TableSettings from './TableSettings.vue'
import TableColorsDialog from './TableColorsDialog.vue'
import Select from '../../shared/Select.vue'
import { ref, onBeforeUnmount, useId } from 'vue'
import { EyeOff, AlignLeft, AlignCenter, AlignRight, AlignJustify, Undo2, Redo2, Bold, Italic, Underline, Strikethrough, Highlighter, Link } from '@lucide/vue'
import { Settings2, Palette, PaintBucket, TableCellsMerge, TableCellsSplit, ImagePlus, Rows2PlusBottom, Columns2PlusRight, Rows3, Columns3, Trash2 as RemoveTable } from '@lucide/vue'
import { blocks } from './blocks'
import ToolbarButton from './ToolbarButton.vue'
import Modal from '../../shared/Modal.vue'
import type { Editor } from '@tiptap/vue-3'

const props = defineProps<{ editor: Editor }>()
const emit = defineEmits<{ pick: [files: FileList] }>()
const picker = ref<HTMLInputElement>()
function selectImage() {
  const input = picker.value!
  if (input.files?.length) emit('pick', input.files)
  input.value = ''
}
const revision = ref(0)
function updateState() { revision.value++ }
props.editor.on('transaction', updateState)
onBeforeUnmount(() => props.editor.off('transaction', updateState))
const alignments = [['left', AlignLeft], ['center', AlignCenter], ['right', AlignRight], ['justify', AlignJustify]] as const
const marks = [
  ['blur', 'Blur text', EyeOff],
  ['bold', 'Bold', Bold], ['italic', 'Italic', Italic], ['underline', 'Underline', Underline],
  ['strike', 'Strikethrough', Strikethrough], ['highlight', 'Highlight', Highlighter],
] as const
const styles = [{ value: 0, label: 'Paragraph' }, ...([1, 2, 3, 4, 5, 6] as const).map(n => ({ value: n, label: 'Heading ' + n }))]
function heading(level: number | undefined) {
  const chain = props.editor.chain().focus()
  if (level) chain.setHeading({ level: level as 1 | 2 | 3 | 4 | 5 | 6 }).run()
  else chain.setParagraph().run()
}
const cellColors = ref(false)
const coloring = ref(false)
const settings = ref(false)
const linkHint = useId()
const linking = ref(false)
const url = ref('')
const invalid = ref(false)
function link() {
  url.value = props.editor.getAttributes('link').href ?? ''
  invalid.value = false
  linking.value = true
}
function apply() {
  if (!linking.value) return
  const href = url.value.trim()
  if (href && (!/^https?:\/\//i.test(href) || !URL.canParse(href) || new URL(href).username || new URL(href).password)) {
    invalid.value = true
    return
  }
  const chain = props.editor.chain().extendMarkRange('link')
  if (href) chain.setLink({ href }).run()
  else chain.unsetLink().run()
  linking.value = false
}
</script>

<template>
  <div class="tools" :data-revision="revision" role="group" aria-label="Text formatting">
    <ToolbarButton label="Undo" :icon="Undo2" :disabled="!editor.can().undo()" @click="editor.chain().focus().undo().run()" />
    <ToolbarButton label="Redo" :icon="Redo2" :disabled="!editor.can().redo()" @click="editor.chain().focus().redo().run()" />
    <Select label="Paragraph style" :model-value="editor.getAttributes('heading').level ?? 0" :options="styles" @update:model-value="heading" />
    <ToolbarButton v-for="[name, label, icon] in marks" :key="name" :label="label" :icon="icon"
      :active="editor.isActive(name)" @click="editor.chain().focus().toggleMark(name).run()" />
    <ToolbarButton v-for="[textAlign, icon] in alignments" :key="textAlign" :label="'Align ' + textAlign"
      :icon="icon" :active="editor.isActive({ textAlign })"
      @click="editor.chain().focus().updateAttributes('paragraph', { textAlign }).updateAttributes('heading', { textAlign }).run()" />
    <input aria-label="Text color" title="Text color" type="color" @change="editor.chain().focus().setColor(($event.target as HTMLInputElement).value).run()" />
    <ToolbarButton label="Link" :icon="Link" :active="editor.isActive('link')" @click="link" />
    <Modal v-if="linking" title="Edit link" @cancel="linking = false">
      <form class="edit-link" @submit.prevent="apply">
        <label>URL<input v-model="url" :aria-describedby="linkHint" :aria-invalid="invalid" @input="invalid = false" autofocus placeholder="https://" /></label>
        <small :id="linkHint">Leave empty to remove the link.</small>
        <p v-if="invalid" role="alert">Enter a valid HTTP or HTTPS URL.</p>
        <div class="dms-actions">
          <button type="button" @click="linking = false">Cancel</button>
          <button type="submit" class="primary">Apply</button>
        </div>
      </form>
    </Modal>
    <ToolbarButton label="Image" :icon="ImagePlus" @click="picker?.click()" />
    <input ref="picker" type="file" hidden accept="image/png,image/webp,image/jpeg" multiple @change="selectImage" />
    <div class="table-tools" role="group" aria-label="Table tools">
      <span>Table</span>
      <ToolbarButton v-for="block in blocks.filter(b => b.type === 'table')" :key="block.type" :icon="block.icon"
        :label="block.label" @click="block.insert(editor); editor.commands.focus()" />
      <template v-if="editor.isActive('table')">
      <ToolbarButton label="Add row" :icon="Rows2PlusBottom" @click="editor.chain().focus().addRowAfter().run()" />
      <ToolbarButton label="Add column" :icon="Columns2PlusRight" @click="editor.chain().focus().addColumnAfter().run()" />
      <ToolbarButton label="Merge cells" :icon="TableCellsMerge" :disabled="!editor.can().mergeCells()" @click="editor.chain().focus().mergeCells().run()" />
      <ToolbarButton label="Split cell" :icon="TableCellsSplit" :disabled="!editor.can().splitCell()" @click="editor.chain().focus().splitCell().run()" />
      <ToolbarButton label="Table settings" :icon="Settings2" @click="settings = true" />
      <TableSettings v-if="settings" :editor="editor" @close="settings = false" />
      <ToolbarButton label="Table colors" :icon="Palette" @click="coloring = true" />
      <TableColorsDialog v-if="coloring" :editor="editor" @close="coloring = false" />
      <ToolbarButton label="Cell colors" :icon="PaintBucket" @click="cellColors = true" />
      <CellColorsDialog v-if="cellColors" :editor="editor" @close="cellColors = false" />
      <ToolbarButton class="remove-axis" label="Delete row" :icon="Rows3" @click="editor.chain().focus().deleteRow().run()" />
      <ToolbarButton class="remove-axis" label="Delete column" :icon="Columns3" @click="editor.chain().focus().deleteColumn().run()" />
      <ToolbarButton label="Delete table" :icon="RemoveTable" @click="editor.chain().focus().deleteTable().run()" />
      </template>
    </div>
    <ToolbarButton v-for="block in blocks.filter(b => b.type !== 'table')" :key="block.type" :icon="block.icon" :label="block.label"
      :active="editor.isActive(block.type)" @click="block.insert(editor); editor.commands.focus()" />
    <template v-if="editor.isActive('callout')">
      <input aria-label="Callout color" title="Callout color" type="color"
        :value="editor.getAttributes('callout').color ?? '#ffffff'"
        @change="editor.chain().focus().updateAttributes('callout', { color: ($event.target as HTMLInputElement).value }).run()" />
      <button type="button" @click="editor.chain().focus().resetAttributes('callout', 'color').run()">Reset color</button>
    </template>
    <slot name="actions" />
  </div>
</template>

<style>
.workspace form.edit-link { display: grid; grid-template-columns: minmax(0, 1fr); gap: 0; }
.edit-link input { display: block; min-width: 0; }
.edit-link small { color: var(--muted); }
.edit-link [role=alert] { margin: .5rem 0 0; padding-left: .6rem; border-left: 3px solid #dc5353; }
.edit-link .dms-actions { flex-wrap: wrap; }
.workspace .edit-link button.primary { background: var(--accent); color: var(--paper); }
.table-tools { display: flex; flex-wrap: wrap; align-items: center; gap: .125rem; padding: .15rem .3rem; border: 1px solid var(--line); background: var(--panel); border-radius: .55rem; }
.table-tools > span { font-size: .8rem; font-weight: 600; color: var(--muted); margin-inline: .3rem; }
.tools[role=group] { border-block: 1px solid var(--line); margin-block: .6rem; background: var(--paper); }
.tools { display: flex; align-items: center; gap: .25rem; flex-wrap: wrap; padding: .4rem 0; }
.tools [aria-pressed=true] { background: var(--tint); color: var(--accent); }
.workspace .tools .tool-button { padding: .45rem; border-radius: .35rem; }
.workspace .tools .tool-button[aria-pressed=true] { background: var(--tint); color: var(--accent); }
.workspace .tools input[type=color] { padding: .15rem; width: 2rem; height: 2rem; }
.remove-axis { position: relative; }
.remove-axis::after { content: '−'; position: absolute; bottom: 2px; right: 1px; border-radius: 50%; background: #b42332; color: white; font: bold 12px/12px sans-serif; width: 12px; }
</style>
