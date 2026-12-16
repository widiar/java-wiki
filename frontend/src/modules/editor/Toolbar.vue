<script setup lang="ts">
import Select from '../../shared/Select.vue'
import { ref, onBeforeUnmount } from 'vue'
import { AlignLeft, AlignCenter, AlignRight, AlignJustify, Undo2, Redo2, Bold, Italic, Underline, Strikethrough, Highlighter, Link } from '@lucide/vue'
import { Table2, ImagePlus, Rows3, Columns3, Trash2 as RemoveTable } from '@lucide/vue'
import { List, ListOrdered, ListChecks, Quote, Minus, MessageSquare, SquareCode } from '@lucide/vue'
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
const blockIcons: Partial<Record<string, typeof List>> = { table: Table2, bulletList: List, orderedList: ListOrdered, taskList: ListChecks, blockquote: Quote,
  horizontalRule: Minus, callout: MessageSquare, codeBlock: SquareCode }
const tools = blocks.flatMap(block => {
  const icon = blockIcons[block.type]
  return icon ? [{ ...block, icon }] : []
})
const marks = [
  ['bold', 'Bold', Bold], ['italic', 'Italic', Italic], ['underline', 'Underline', Underline],
  ['strike', 'Strikethrough', Strikethrough], ['highlight', 'Highlight', Highlighter],
] as const
const styles = [{ value: 0, label: 'Paragraph' }, ...([1, 2, 3, 4, 5, 6] as const).map(n => ({ value: n, label: 'Heading ' + n }))]
function heading(level: number | undefined) {
  const chain = props.editor.chain().focus()
  if (level) chain.setHeading({ level: level as 1 | 2 | 3 | 4 | 5 | 6 }).run()
  else chain.setParagraph().run()
}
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
      <form @submit.prevent="apply">
        <label>URL<input v-model="url" autofocus placeholder="https://" /></label>
        <small>Leave empty to remove the link.</small>
        <p v-if="invalid" role="alert">Enter a valid HTTP or HTTPS URL.</p>
        <div class="dms-actions">
          <button type="button" @click="linking = false">Cancel</button>
          <button type="submit" class="primary">Apply</button>
        </div>
      </form>
    </Modal>
    <ToolbarButton label="Image" :icon="ImagePlus" @click="picker?.click()" />
    <input ref="picker" type="file" hidden accept="image/png,image/webp,image/jpeg" multiple @change="selectImage" />
    <template v-if="editor.isActive('table')">
      <ToolbarButton label="Add row" :icon="Rows3" @click="editor.chain().focus().addRowAfter().run()" />
      <ToolbarButton label="Add column" :icon="Columns3" @click="editor.chain().focus().addColumnAfter().run()" />
      <ToolbarButton label="Delete table" :icon="RemoveTable" @click="editor.chain().focus().deleteTable().run()" />
    </template>
    <ToolbarButton v-for="block in tools" :key="block.type" :icon="block.icon" :label="block.label"
      :active="editor.isActive(block.type)" @click="block.insert(editor); editor.commands.focus()" />
    <slot name="actions" />
    <details class="extra-tools">
      <summary>More</summary>
      <div class="tools"><slot /></div>
    </details>
  </div>
</template>

<style>
.extra-tools summary { padding: .4rem; cursor: pointer; color: var(--accent); }
.extra-tools[open] { flex-basis: 100%; }
.tools[role=group] { border-block: 1px solid var(--line); margin-block: .6rem; background: var(--paper); }
.tools { display: flex; align-items: center; gap: .25rem; flex-wrap: wrap; padding: .4rem 0; }
.tools [aria-pressed=true] { background: var(--tint); color: var(--accent); }
.workspace .tools .tool-button { padding: .45rem; border-radius: .35rem; }
.workspace .tools .tool-button[aria-pressed=true] { background: var(--tint); color: var(--accent); }
.workspace .tools input[type=color] { padding: .15rem; width: 2rem; height: 2rem; }
</style>
