<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount } from 'vue'
import type { Editor } from '@tiptap/vue-3'
import { selectedRect } from '@tiptap/pm/tables'
import { PaintBucket, TableCellsMerge, TableCellsSplit, Rows3, Columns3 } from '@lucide/vue'

const props = defineProps<{ editor: Editor; x: number; y: number }>()
const emit = defineEmits<{ close: []; colors: [] }>()
const menu = ref<HTMLElement>()
const { editor } = props
const { top, bottom, left, right, map } = selectedRect(editor.state)
const range = (start: number, end: number) => start + 1 === end ? String(end) : (start + 1) + '–' + end
const actions = [
  { icon: TableCellsMerge, name: 'Merge cells', command: 'mergeCells', show: editor.can().mergeCells() },
  { icon: TableCellsSplit, name: 'Unmerge cells', command: 'splitCell', show: editor.can().splitCell() },
  { icon: Rows3, name: 'Delete ' + (bottom - top > 1 ? 'rows ' : 'row ') + range(top, bottom), command: 'deleteRow', show: true, disabled: bottom - top === map.height },
  { icon: Columns3, name: 'Delete ' + (right - left > 1 ? 'columns ' : 'column ') + range(left, right), command: 'deleteColumn', show: true, disabled: right - left === map.width },
] as const
function run(action: typeof actions[number]) {
  emit('close')
  editor.chain().focus(undefined, { scrollIntoView: false })[action.command]().run()
}
function outside(event: Event) {
  if (!menu.value?.contains(event.target as Node)) emit('close')
}
function escape(event: KeyboardEvent) {
  if (event.key === 'Escape') {
    emit('close')
    editor.view.focus()
  }
}
onMounted(() => {
  const el = menu.value!
  el.style.left = Math.max(4, Math.min(props.x, innerWidth - el.offsetWidth - 8)) + 'px'
  el.style.top = Math.max(4, Math.min(props.y, innerHeight - el.offsetHeight - 8)) + 'px'
  el.querySelector<HTMLButtonElement>('button:enabled')?.focus({ preventScroll: true })
  document.addEventListener('pointerdown', outside, true)
  document.addEventListener('focusin', outside)
  document.addEventListener('keydown', escape)
  window.addEventListener('scroll', outside, true)
})
onBeforeUnmount(() => {
  document.removeEventListener('pointerdown', outside, true)
  document.removeEventListener('focusin', outside)
  document.removeEventListener('keydown', escape)
  window.removeEventListener('scroll', outside, true)
})
</script>

<template>
  <div ref="menu" class="table-menu" role="group" aria-label="Table actions" @contextmenu.prevent @mousedown.prevent>
    <button type="button" @click="emit('colors')">
      <PaintBucket :size="16" aria-hidden="true" />Cell colors
    </button>
    <template v-for="action in actions" :key="action.command">
      <button v-if="action.show" type="button" :disabled="'disabled' in action && action.disabled"
        :class="{ destructive: action.command.startsWith('delete') }" @click="run(action)">
        <component :is="action.icon" :size="16" aria-hidden="true" />{{ action.name }}
      </button>
    </template>
  </div>
</template>

<style scoped>
.table-menu { position: fixed; z-index: 100; display: grid; min-width: 12rem; padding: .3rem;
  background: var(--paper); color: var(--ink); border: 1px solid var(--line); border-radius: .65rem; box-shadow: 0 6px 24px #10284830; }
.table-menu button { justify-content: flex-start; gap: .6rem; padding: .55rem .7rem; }
.table-menu button.destructive { color: #b42332; }
[data-theme=dark] .table-menu button.destructive { color: #ff9eaa; }
</style>
