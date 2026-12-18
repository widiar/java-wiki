<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { ChevronRight, Folder, FolderOpen, Ellipsis, Plus, FileText } from '@lucide/vue'
import { branch, pageHref, type Item } from './tree'

const props = defineProps<{ pages: Item[]; spaces: { id: number; name: string }[]; active?: number; username?: string }>()
defineEmits<{ add: [space: number]; actions: [page: Item]; spaceActions: [space: { id: number; name: string }] }>()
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
  <div ref="root" class="space-tree">
    <section v-for="space in spaces" :key="space.id">
      <div class="tree-row">
        <button class="space-toggle" :aria-expanded="open.has('s'+space.id)" @click="toggle('s'+space.id)">
          <ChevronRight class="caret" :size="14" />
          <component :is="open.has('s'+space.id) ? FolderOpen : Folder" :size="16" />
          <span :title="space.name">{{ space.name }}</span>
        </button>
        <button v-if="username" class="row-action" title="New page" :aria-label="'New page in '+space.name" @click="$emit('add', space.id)"><Plus :size="16" /></button>
        <button v-if="username" class="row-action" title="Space actions" :aria-label="'Space actions for '+space.name"
          @click="$emit('spaceActions', space)"><Ellipsis :size="16" /></button>
      </div>
      <template v-if="open.has('s'+space.id)">
        <small v-if="!children.has('s'+space.id)">No pages yet</small>
        <div v-for="{ item, depth, expandable } in visible(space.id)" :key="item.id" class="tree-row"
          :style="{ paddingLeft: Math.min(depth + 1, 6) * 12 + 'px' }" :class="{ current: active === item.id }">
          <button v-if="expandable" :aria-expanded="open.has('p'+item.id)" :aria-label="'Toggle '+item.title" @click="toggle('p'+item.id)">
            <ChevronRight class="caret" :size="14" />
          </button>
          <span v-else class="spacer"></span>
          <a :href="pageHref(item)" :aria-current="active === item.id ? 'page' : undefined" :title="item.title">
            <FileText :size="15" /><span>{{ item.title }}</span>
          </a>
          <button v-if="username" class="row-action" title="Page actions" :aria-label="'Actions for '+item.title" @click="$emit('actions', item)"><Ellipsis :size="16" /></button>
        </div>
      </template>
    </section>
  </div>
</template>

<style scoped>
.tree-row { display: flex; align-items: center; border-radius: .5rem; font-size: .89rem; min-height: 2.2rem; }
.tree-row:hover { background: color-mix(in srgb, var(--tint) 55%, transparent); }
.tree-row.current { background: var(--tint); color: var(--accent); font-weight: 600; }
.workspace .tree-row button { padding: .35rem; gap: .4rem; }
.workspace .tree-row a, .tree-row .space-toggle { display: flex; flex: 1; min-width: 0; align-items: center; gap: .4rem; padding-block: .45rem; text-decoration: none; color: inherit; }
.space-toggle { font-weight: 600; }
.tree-row svg { flex: none; color: var(--muted); }
.tree-row span { white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.spacer { flex: 0 0 25px; }
[aria-expanded=true] .caret { transform: rotate(90deg); }
small { display: block; padding: .4rem 1.7rem; color: var(--muted); }
@media (hover:hover) {
  .tree-row:not(:hover):not(:focus-within) .row-action { opacity: 0; }
}
</style>
