<script setup lang="ts">
import { activateBlur } from '../editor/blur'
import Modal from '../../shared/Modal.vue'
import { computed, ref, onMounted, onUnmounted, shallowRef } from 'vue'
import { EditorContent, Editor } from '@tiptap/vue-3'
import { branch, canonicalHash, pageFromHash, pageHref, type Item } from './tree'
import Tree from './Tree.vue'
import { CalendarDays, Database, Wrench, ChevronRight } from '@lucide/vue'
import Exporter from '../exporter/Exporter.vue'
import Calendar from '../calendar/Calendar.vue'
import Shell from '../platform/Shell.vue'
import { documentExtensions } from '../editor/document'
import { draftFiles } from '../editor/images'
import { api, message } from './api'

import type { Account } from '../identity/session'
const props = defineProps<{account?:Account}>()
defineEmits<{ login: []; passwordChanged: []; logout: [] }>()
type Page = { id: number; title: string; content: string }
const pages = ref<(Item & { spaceName: string })[]>([])
const spaces = computed(() => Array.from(new Map(pages.value.map(p => [p.space, p.spaceName])), ([id, name]) => ({ id, name })))
const current = ref<Page>()
const editor = shallowRef<Editor>()
const error = ref('')
const restricted = ref(false)
function reveal(event: MouseEvent | KeyboardEvent) {
  activateBlur(event, () => { restricted.value = true })
}
const calendar = ref(false)
const exporting = ref(false)
const busy = ref(true)
let request = 0

/**
 * Loads the public tree and the page named by the hash into a read-only editor.
 * `request` drops results of an older load that finished after a newer one started.
 */
async function load() {
  restricted.value = false
  calendar.value = location.hash === "#calendar"
  exporting.value = props.account?.role === 'KLA' && location.hash === "#database-exporter"
  const token = ++request
  current.value = undefined
  editor.value?.destroy()
  editor.value = undefined
  error.value = ''
  busy.value = true
  try {
    pages.value = []
    const tree = await api<typeof pages.value>('public/pages')
    if (token !== request) return
    pages.value = tree
    if (calendar.value || exporting.value) return
    const id = await pageFromHash(location.hash, tree, query => api<number>('public/resolve?' + query))
    if (token !== request || id === undefined) return
    const page = await api<Page>('public/pages/' + id)
    if (token !== request) return
    editor.value = new Editor({
      extensions: documentExtensions(draftFiles(), true),
      content: JSON.parse(page.content), editable: false,
    })
    current.value = page
    canonicalHash(tree, page.id)
  } catch (e) {
    if (token === request) error.value = message(e)
  } finally {
    if (token === request) busy.value = false
  }
}

onMounted(() => {
  load()
  window.addEventListener('hashchange', load)
  window.addEventListener('pageshow', load)
})
onUnmounted(() => {
  request++
  window.removeEventListener('hashchange', load)
  window.removeEventListener('pageshow', load)
  editor.value?.destroy()
})
</script>
<template>
  <Shell @password-changed="$emit('passwordChanged')" :username="account?.username" @logout="$emit('logout')" :pages="pages" :spaces="spaces" :active="current?.id" @login="$emit('login')">
    <template #sidebar>
      <div class="spaces">
        <h2>Spaces</h2>
        <Tree :pages="pages" :spaces="spaces" :active="current?.id" />
      </div>
    </template>
    <template #utilities>
      <nav class="utilities" aria-label="Workspace actions">
        <a href="#calendar" :aria-current="calendar ? 'page' : undefined"><CalendarDays :size="16" aria-hidden="true" />Calendar</a>
        <details v-if="account?.role === 'KLA'" :open="exporting">
          <summary><Wrench :size="16" aria-hidden="true" />Tools<ChevronRight :size="14" aria-hidden="true" /></summary>
          <a href="#database-exporter" :aria-current="exporting ? 'page' : undefined"><Database :size="15" aria-hidden="true"/>Database Exporter</a>
        </details>
      </nav>
    </template>
    <template #breadcrumb>
      <a href="#">Home</a>
      <template v-if="calendar"> / Calendar</template>
      <template v-if="exporting"> / Database Exporter</template>
      <template v-for="p in branch(pages, current?.id ?? 0)" :key="p.id">
        / <a :href="pageHref(p)">{{ p.title }}</a>
      </template>
    </template>
    <Exporter v-if="exporting" />
    <Calendar v-else-if="calendar" :username="account?.username" />
    <p v-else-if="busy" role="status">Loading…</p>
    <p v-else-if="error" role="alert">{{ error }}</p>
    <article v-else-if="current" @click.capture="reveal" @keydown.capture="reveal">
      <h1>{{ current.title }}</h1>
      <EditorContent :editor="editor" />
    </article>
    <p v-else-if="!pages.length">No public pages yet.</p>
    <p v-else-if="account">Browse public pages from the sidebar.</p>
    <p v-else>Browse public pages or sign in to access your workspace.</p>
    <Modal v-if="restricted" title="Admin access required" @cancel="restricted = false">
      <p>Only administrators can view this text.</p>
      <div class="dms-actions">
        <button type="button" @click="restricted = false">Close</button>
        <button v-if="!account" type="button" class="primary" @click="$emit('login')">Sign in</button>
      </div>
    </Modal>
  </Shell>
</template>
