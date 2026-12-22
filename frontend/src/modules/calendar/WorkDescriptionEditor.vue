<script setup lang="ts">
import { onBeforeUnmount, shallowRef, watch } from 'vue'
import { Editor, EditorContent } from '@tiptap/vue-3'
import StarterKit from '@tiptap/starter-kit'
import { List, ListOrdered } from '@lucide/vue'
import { parseDescriptionToDoc, serializeDocToDescription } from './workDescription'

const props = defineProps<{ modelValue: string; disabled?: boolean }>()
const emit = defineEmits<{ 'update:modelValue': [value: string] }>()

let lastEmitted = props.modelValue
const editor = shallowRef<Editor>(
  new Editor({
    editable: !props.disabled,
    extensions: [
      StarterKit.configure({
        blockquote: false,
        bold: false,
        code: false,
        codeBlock: false,
        heading: false,
        horizontalRule: false,
        italic: false,
        link: false,
        strike: false,
        underline: false,
      }),
    ],
    content: parseDescriptionToDoc(props.modelValue),
    onUpdate({ editor: current }) {
      const next = serializeDocToDescription(current.getJSON())
      lastEmitted = next
      emit('update:modelValue', next)
    },
  }),
)

watch(() => props.disabled, value => {
  editor.value.setEditable(!value)
})

watch(() => props.modelValue, value => {
  if (value === lastEmitted) return
  lastEmitted = value
  editor.value.commands.setContent(parseDescriptionToDoc(value), { emitUpdate: false })
})

onBeforeUnmount(() => {
  editor.value.destroy()
})
</script>

<template>
  <div class="work-editor" :class="{ disabled }">
    <div class="work-editor-bar" role="toolbar" aria-label="Format deskripsi">
      <button type="button" aria-label="Bullet list" title="Bullet list" :disabled="disabled"
        :aria-pressed="editor.isActive('bulletList')"
        @mousedown.prevent
        @click="editor.chain().focus().toggleBulletList().run()">
        <List :size="15" aria-hidden="true" />
      </button>
      <button type="button" aria-label="Numbered list" title="Numbered list" :disabled="disabled"
        :aria-pressed="editor.isActive('orderedList')"
        @mousedown.prevent
        @click="editor.chain().focus().toggleOrderedList().run()">
        <ListOrdered :size="15" aria-hidden="true" />
      </button>
    </div>
    <EditorContent :editor="editor" class="work-editor-body" />
  </div>
</template>

<style scoped>
.work-editor {
  margin-top: .35rem;
  border: 1px solid var(--line);
  border-radius: .45rem;
  background: var(--paper);
  overflow: hidden;
}
.work-editor.disabled { opacity: .6; }
.work-editor:focus-within { border-color: var(--accent); outline: 1px solid var(--accent); }
.work-editor-bar {
  display: flex; align-items: center; gap: .2rem;
  padding: .25rem .35rem;
  border-bottom: 1px solid var(--line);
  background: var(--panel);
}
.workspace .work-editor-bar button {
  padding: .28rem .4rem; border-radius: .35rem; color: var(--muted);
}
.workspace .work-editor-bar button[aria-pressed=true] {
  background: var(--tint); color: var(--accent);
}
.work-editor-body :deep(.tiptap) {
  min-height: 4.2rem;
  padding: .5rem .65rem;
  outline: none;
  font-size: .88rem;
  line-height: 1.45;
  color: var(--ink);
}
.work-editor-body :deep(.tiptap p) { margin: 0; }
.work-editor-body :deep(.tiptap p + p) { margin-top: .25rem; }
.work-editor-body :deep(.tiptap ul),
.work-editor-body :deep(.tiptap ol) { margin: 0; padding-left: 1.35rem; }
.work-editor-body :deep(.tiptap ul) { list-style: disc; }
.work-editor-body :deep(.tiptap ol) { list-style: decimal; }
</style>
