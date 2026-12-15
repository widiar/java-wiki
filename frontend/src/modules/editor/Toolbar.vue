<script setup lang="ts">
import type { Editor } from '@tiptap/vue-3'

const props = defineProps<{ editor: Editor }>()
const marks = [
  ['bold', 'Tebal', 'B'], ['italic', 'Miring', 'I'], ['underline', 'Garis bawah', 'U'],
  ['strike', 'Coret', 'S'], ['highlight', 'Sorot', 'Sorot'],
]
function heading(event: Event) {
  const level = Number((event.target as HTMLSelectElement).value) as 1 | 2 | 3 | 4 | 5 | 6
  const chain = props.editor.chain().focus()
  if (level) chain.setHeading({ level }).run()
  else chain.setParagraph().run()
}
function link() {
  const href = window.prompt('Alamat tautan HTTP atau HTTPS. Kosongkan untuk melepas tautan.', props.editor.getAttributes('link').href ?? '')
  if (href === null) return
  const chain = props.editor.chain().focus().extendMarkRange('link')
  if (!href) chain.unsetLink().run()
  else if (/^https?:\/\//i.test(href)) chain.setLink({ href }).run()
  else window.alert('Gunakan alamat HTTP atau HTTPS.')
}
</script>

<template>
  <div class="tools" role="group" aria-label="Format teks">
    <select aria-label="Gaya paragraf" :value="editor.getAttributes('heading').level ?? 0" @change="heading">
      <option value="0">Paragraf</option>
      <option v-for="n in 6" :key="n" :value="n">Judul {{ n }}</option>
    </select>
    <button v-for="[name, label, text] in marks" :key="name" :title="label" :aria-label="label"
      :aria-pressed="editor.isActive(name)" :class="name" @click="editor.chain().focus().toggleMark(name).run()">{{ text }}</button>
    <input aria-label="Warna teks" type="color" @change="editor.chain().focus().setColor(($event.target as HTMLInputElement).value).run()" />
    <button @click="link">Tautan</button>
    <template v-if="editor.isActive('table')">
      <button @click="editor.chain().focus().addRowAfter().run()">＋ Baris</button>
      <button @click="editor.chain().focus().addColumnAfter().run()">＋ Kolom</button>
      <button @click="editor.chain().focus().deleteTable().run()">Hapus tabel</button>
    </template>
    <slot />
  </div>
</template>

<style>
.tools { display: flex; align-items: center; gap: .25rem; flex-wrap: wrap; padding: .4rem 0; }
.tools [aria-pressed=true] { background: var(--tint); color: var(--accent); }
.tools .bold { font-weight: 800; }
.tools .italic { font-style: italic; }
.tools .underline { text-decoration: underline; }
.tools .strike { text-decoration: line-through; }
.workspace .tools input[type=color] { padding: .15rem; width: 2rem; height: 2rem; }
</style>
