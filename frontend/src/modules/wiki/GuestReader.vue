<script setup lang="ts">
import { ref, onMounted, onUnmounted, shallowRef } from 'vue'
import { EditorContent, Editor } from '@tiptap/vue-3'
import Shell from '../platform/Shell.vue'
import { documentExtensions } from '../editor/document'
import { draftFiles } from '../editor/images'
import { api, message } from './api'

defineEmits<{ login: [] }>()
type Page = { id: number; title: string; content: string }
const current = ref<Page>()
const editor = shallowRef<Editor>()
const error = ref('')
const busy = ref(true)
let request = 0

async function load() {
  const token = ++request
  current.value = undefined
  editor.value?.destroy()
  editor.value = undefined
  error.value = ''
  busy.value = true
  try {
    const id = location.hash.match(/^#page-(\d+)$/)?.[1]
    if (!id) return
    const page = await api<Page>('public/pages/' + id)
    if (token !== request) return
    editor.value = new Editor({
      extensions: documentExtensions(draftFiles()),
      content: JSON.parse(page.content), editable: false,
    })
    current.value = page
  } catch (e) {
    if (token === request) error.value = message(e)
  } finally {
    if (token === request) busy.value = false
  }
}

onMounted(() => {
  load()
  window.addEventListener('hashchange', load)
})
onUnmounted(() => {
  request++
  window.removeEventListener('hashchange', load)
  editor.value?.destroy()
})
</script>
<template>
  <Shell @login="$emit('login')">
    <p v-if="busy" role="status">Loading…</p>
    <p v-else-if="error" role="alert">{{ error }}</p>
    <article v-else-if="current">
      <h1>{{ current.title }}</h1>
      <EditorContent :editor="editor" />
    </article>
    <p v-else>Browse public pages or sign in to access your workspace.</p>
  </Shell>
</template>
