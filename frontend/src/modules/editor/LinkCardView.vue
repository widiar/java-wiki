<script setup lang="ts">
import { computed, ref } from 'vue'
import { NodeViewContent, NodeViewWrapper, nodeViewProps } from '@tiptap/vue-3'
import { ArrowUpRight, ChevronRight, Pencil, Trash2 } from '@lucide/vue'
import { validCardUrl, type CardActions, type CardData } from './linkCard'

const props = defineProps(nodeViewProps)
const actions = props.extension.options.actions as CardActions | undefined
const editing = computed(() => actions?.enabled() ?? false)
const card = computed(() => props.node.attrs as CardData)
const empty = computed(() => props.node.childCount === 1 && props.node.firstChild?.type.name === 'paragraph' && !props.node.firstChild.content.size)
const open = ref(editing.value)
function edit() {
  const pos = props.getPos()
  if (pos !== undefined) actions?.edit(card.value, pos)
}
</script>

<template>
  <NodeViewWrapper class="link-card">
    <div class="card-row" contenteditable="false">
      <button type="button" class="summary" :aria-expanded="open" :disabled="empty && !editing" @click="open = !open">
        <ChevronRight :size="17" :class="{ expanded: open, invisible: empty && !editing }" aria-hidden="true" />
        <span><strong>{{ card.title }}</strong><span v-if="card.description" class="description">{{ card.description }}</span></span>
      </button>
      <div class="links">
        <template v-for="(link, i) in card.links" :key="i">
          <a v-if="validCardUrl(link.url)" :href="link.url" target="_blank" rel="noopener noreferrer"
            :aria-label="card.title + ' ' + link.label">{{ link.label }}<ArrowUpRight :size="15" aria-hidden="true" /></a>
        </template>
        <template v-if="editing">
          <button type="button" aria-label="Edit link card" title="Edit link card" @click="edit"><Pencil :size="16" /></button>
          <button type="button" aria-label="Delete link card" title="Delete link card" @click="deleteNode()"><Trash2 :size="16" /></button>
        </template>
      </div>
    </div>
    <div v-show="open && (editing || !empty)" class="details">
      <small v-if="editing" contenteditable="false">Details · Visible to everyone who can read this page. Use a vault link for passwords.</small>
      <NodeViewContent class="card-content" />
    </div>
  </NodeViewWrapper>
</template>

<style scoped>
.link-card { container-type: inline-size; overflow-wrap: anywhere; }
.link-card + .link-card { border-top: 1px solid var(--line); }
.card-row, .links, .links a { display: flex; align-items: center; gap: .5rem; }
.card-row { padding: 1rem 0; justify-content: space-between; gap: 1rem; }
.workspace .card-row .summary { display: flex; align-items: flex-start; text-align: left; gap: .65rem; padding: 0;
  background: transparent; color: var(--ink); font-size: 1.05rem; line-height: 1.45; min-width: 0; opacity: 1; }
.summary:disabled { cursor: default; }
.summary:enabled:hover strong { color: var(--accent); }
.summary svg { flex: none; margin-top: .22rem; }
.expanded { transform: rotate(90deg); }
.invisible { visibility: hidden; }
.description, small { display: block; color: var(--muted); font-size: .92rem; margin-top: .25rem; font-weight: 400; }
.links { flex-wrap: wrap; justify-content: flex-end; max-width: 55%; }
.links a { text-decoration: none; color: var(--ink); border: 1px solid var(--line); border-radius: .55rem;
  font-size: .9rem; padding: .35rem .6rem; line-height: 1.5; }
.links a:hover { color: var(--accent); background: var(--tint); border-color: var(--accent); }
.links svg { flex: none; }
.details { margin: 0 0 1rem 1.7rem; }
.details small { font-size: .8rem; }
.card-content :deep(p) { margin: .25rem 0; }
[contenteditable=true] .card-content { border-left: 2px solid var(--line); padding-left: .75rem; }
@container (max-width: 32rem) {
  .card-row { align-items: stretch; flex-direction: column; gap: .6rem; }
  .links { justify-content: flex-start; max-width: none; margin-left: 1.7rem; }
}
[data-callout] .link-card .links a {
  color: var(--callout-bg, var(--tint)); background: var(--callout-ink, var(--ink)); border-color: var(--callout-ink, var(--ink));
}
[data-callout] .link-card .links a:hover { text-decoration: underline; }
[data-callout][data-color] .link-card .summary,
[data-callout][data-color] .link-card .description,
[data-callout][data-color] .link-card .summary:hover strong { color: var(--callout-ink); }
</style>
