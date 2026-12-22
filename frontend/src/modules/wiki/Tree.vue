<script setup lang="ts">
import { computed, h, nextTick, ref, watch, type Component } from 'vue'
import { ChevronRight, Folder, FolderOpen, Ellipsis, Plus, FileText } from '@lucide/vue'
import { branch, pageHref, pageDrop, type IconTarget, type PageMove, type Item } from './tree'

type Space = { id: number; name: string; icon?: string | null }
const props = defineProps<{ pages: Item[]; spaces: Space[]; active?: number; username?: string }>()
const emit = defineEmits<{ move: [target: PageMove]; reorder: [id: number, before: number | null]; add: [space: number]; actions: [page: Item]; spaceActions: [space: { id: number; name: string }]; icon: [target: IconTarget] }>()
const Glyph = ({ icon, fallback }: { icon?: string | null; fallback: Component }) =>
  icon ? h('span', { class: 'emoji', 'aria-hidden': true }, icon) : h(fallback, { size: 16 })
Glyph.props = ['icon', 'fallback']
type Drag = { kind: 'page' | 'space'; id: number }
const dragging = ref<Drag>()
const hint = ref<{ key: string; zone: 'above' | 'inside' | 'below' }>()
function start(event: DragEvent, kind: Drag['kind'], id: number) {
  if (!props.username || !event.dataTransfer) return
  dragging.value = { kind, id }
  event.dataTransfer.effectAllowed = 'move'
  event.dataTransfer.setData('application/x-dms-tree', String(id))
}
function reset() {
  dragging.value = undefined
  hint.value = undefined
}
/**
 * dragover/drop handler for the sidebar. A space can be dropped above/below another space.
 * A page dropped on a page goes above (top 30%), below (bottom 30%) or inside it; dropped on a
 * space header it becomes a root page there. dragover only shows the hint; drop emits the move.
 */
function drag(event: DragEvent, space: number, item?: Item) {
  const source = dragging.value
  if (!source || !props.username) return
  hint.value = undefined
  const rect = (event.currentTarget as HTMLElement).getBoundingClientRect()
  const ratio = (event.clientY - rect.top) / rect.height
  const drop = event.type === 'drop'
  if (drop) reset()
  event.preventDefault()
  if (source.kind === 'space') {
    if (source.id === space) return
    const above = !item && ratio < .5
    if (!drop) {
      hint.value = { key: 's' + space, zone: above ? 'above' : 'below' }
      return
    }
    const others = props.spaces.filter(s => s.id !== source.id)
    const index = others.findIndex(s => s.id === space)
    emit('reorder', source.id, above ? space : others[index + 1]?.id ?? null)
    return
  }
  const zone = !item ? 'inside' : ratio < .3 ? 'above' : ratio > .7 ? 'below' : 'inside'
  const move = item ? pageDrop(props.pages, source.id, item, zone)
    : { id: source.id, space, parent: null, before: null }
  if (!move) {
    if (event.dataTransfer) event.dataTransfer.dropEffect = 'none'
    return
  }
  if (!drop) {
    hint.value = { key: item ? 'p' + item.id : 's' + space, zone }
    return
  }
  open.value.add('s' + space)
  if (move.parent !== null) open.value.add('p' + move.parent)
  emit('move', move)
}
const key = 'dms-tree:' + (props.username ? 'member:' + props.username : 'guest')
function saved(): Set<string> {
  try { return new Set(JSON.parse(localStorage.getItem(key) ?? '[]')) }
  catch { return new Set() }
}
const open = ref(saved())
function toggle(id: string) {
  if (!open.value.delete(id)) open.value.add(id)
}
watch(open, value => localStorage.setItem(key, JSON.stringify([...value])), { deep: true })
const root = ref<HTMLElement>()
watch(() => [props.active, props.pages, props.spaces], async () => {
  const path = branch(props.pages, props.active ?? 0)
  if (!path.length) return
  open.value.add('s' + path[0].space)
  for (const p of path.slice(0,-1)) open.value.add('p' + p.id)
  await nextTick()
  root.value?.querySelector('[aria-current=page]')?.scrollIntoView?.({ block: 'nearest' })
}, { immediate: true })

// Index once per tree update. Collapsed branches do not create DOM rows.
const children = computed(() => {
  const groups = new Map<string, Item[]>()
  for (const item of props.pages) {
    const owner = item.parent === null ? 's' + item.space : 'p' + item.parent
    if (!groups.has(owner)) groups.set(owner, [])
    groups.get(owner)!.push(item)
  }
  return groups
})
/** Rows to render for a space: depth-first, skipping children of collapsed pages. */
function visible(space: number) {
  const rows: { item: Item; depth: number; expandable: boolean }[] = []
  const stack = (children.value.get('s' + space) ?? []).map(item => ({ item, depth: 0 })).reverse()
  while (stack.length) {
    const { item, depth } = stack.pop()!
    const id = 'p' + item.id
    const nested = children.value.get(id)
    rows.push({ item, depth, expandable: !!nested })
    if (nested && open.value.has(id)) {
      for (let i = nested.length - 1; i >= 0; i--) stack.push({ item: nested[i], depth: depth + 1 })
    }
  }
  return rows
}
</script>

<template>
  <div ref="root" class="space-tree" @dragend="reset" @dragleave.self="hint = undefined">
    <section v-for="space in spaces" :key="space.id"
      :data-drop="dragging?.kind === 'space' && hint?.key === 's'+space.id ? hint.zone : undefined">
      <div class="tree-row" :draggable="!!username" :data-drop="dragging?.kind === 'page' && hint?.key === 's'+space.id ? hint.zone : undefined"
        @dragstart="start($event, 'space', space.id)" @dragover="drag($event, space.id)" @drop="drag($event, space.id)">
        <template v-if="username">
          <button tabindex="-1" aria-hidden="true" :aria-expanded="open.has('s'+space.id)" @click="toggle('s'+space.id)"><ChevronRight class="caret" :size="14" /></button>
          <button class="tree-icon" title="Change icon" :aria-label="'Change icon for '+space.name"
            @click="$emit('icon', { kind: 'spaces', id: space.id, name: space.name, icon: space.icon })">
            <Glyph :icon="space.icon" :fallback="open.has('s'+space.id) ? FolderOpen : Folder" />
          </button>
        </template>
        <button class="space-toggle" :aria-expanded="open.has('s'+space.id)" @click="toggle('s'+space.id)">
          <template v-if="!username">
            <ChevronRight class="caret" :size="14" />
            <Glyph :icon="space.icon" :fallback="open.has('s'+space.id) ? FolderOpen : Folder" />
          </template>
          <span :title="space.name">{{ space.name }}</span>
        </button>
        <button v-if="username" class="row-action" title="New page" :aria-label="'New page in '+space.name" @click="$emit('add', space.id)"><Plus :size="16" /></button>
        <button v-if="username" class="row-action" title="Space actions" :aria-label="'Space actions for '+space.name"
          @click="$emit('spaceActions', space)"><Ellipsis :size="16" /></button>
      </div>
      <template v-if="open.has('s'+space.id)">
        <small v-if="!children.has('s'+space.id)">No pages yet</small>
        <div v-for="{ item, depth, expandable } in visible(space.id)" :key="item.id" class="tree-row"
          :draggable="!!username" :data-drop="hint?.key === 'p'+item.id ? hint.zone : undefined"
          @dragstart="start($event, 'page', item.id)" @dragover="drag($event, space.id, item)" @drop="drag($event, space.id, item)"
          :style="{ paddingLeft: Math.min(depth + 1, 6) * 12 + 'px' }" :class="{ current: active === item.id }">
          <button v-if="expandable" :aria-expanded="open.has('p'+item.id)" :aria-label="'Toggle '+item.title" @click="toggle('p'+item.id)">
            <ChevronRight class="caret" :size="14" />
          </button>
          <span v-else class="spacer"></span>
          <button v-if="username" class="tree-icon" title="Change icon" :aria-label="'Change icon for '+item.title"
            @click="$emit('icon', { kind: 'pages', id: item.id, name: item.title, icon: item.icon })">
            <Glyph :icon="item.icon" :fallback="FileText" />
          </button>
          <a :draggable="username ? false : undefined" :href="pageHref(item)" :aria-current="active === item.id ? 'page' : undefined" :title="item.title">
            <Glyph v-if="!username" :icon="item.icon" :fallback="FileText" /><span>{{ item.title }}</span>
          </a>
          <button v-if="username" class="row-action" title="Page actions" :aria-label="'Actions for '+item.title" @click="$emit('actions', item)"><Ellipsis :size="16" /></button>
        </div>
      </template>
    </section>
  </div>
</template>

<style scoped>
[data-drop=above] { box-shadow: 0 -3px var(--accent); }
[data-drop=below] { box-shadow: 0 3px var(--accent); }
.tree-row[data-drop=inside] { outline: 2px solid var(--accent); outline-offset: -2px; background: var(--tint); }
.tree-row { display: flex; align-items: center; border-radius: .5rem; font-size: .89rem; min-height: 2.2rem; }
.tree-row:hover { background: color-mix(in srgb, var(--tint) 55%, transparent); }
.tree-row.current { background: var(--tint); color: var(--accent); font-weight: 600; }
.workspace .tree-row button { padding: .35rem; gap: .4rem; }
.workspace .tree-row a, .tree-row .space-toggle { display: flex; flex: 1; min-width: 0; align-items: center; gap: .4rem; padding-block: .45rem; text-decoration: none; color: inherit; }
.space-toggle { font-weight: 600; }
.tree-row svg { flex: none; color: var(--muted); }
.tree-row span { white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.tree-row .emoji { flex: none; width: 16px; overflow: visible; text-align: center; line-height: 1; }
.workspace .tree-row .tree-icon:hover { background: var(--line); }
.spacer { flex: 0 0 25px; }
[aria-expanded=true] .caret { transform: rotate(90deg); }
small { display: block; padding: .4rem 1.7rem; color: var(--muted); }
@media (hover:hover) {
  .tree-row:not(:hover):not(:focus-within) .row-action { opacity: 0; }
}
</style>
