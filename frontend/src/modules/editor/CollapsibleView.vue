<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { NodeViewContent, NodeViewWrapper, nodeViewProps } from '@tiptap/vue-3'
import { ChevronRight } from '@lucide/vue'

const props = defineProps(nodeViewProps)
const editing = computed(() => props.extension.options.editing?.() ?? props.editor.isEditable)
const open = ref(false)
watch(editing, () => { open.value = false })
</script>

<template>
  <NodeViewWrapper class="section-block">
    <div contenteditable="false">
      <input v-if="editing" aria-label="Section title" placeholder="Section title"
        :value="node.attrs.title" @input="updateAttributes({ title: ($event.target as HTMLInputElement).value })"
        @keydown.stop />
      <button v-else type="button" :aria-expanded="open" @click="open = !open">
        <ChevronRight :size="17" aria-hidden="true" />{{ node.attrs.title.trim() || 'Section' }}
      </button>
    </div>
    <NodeViewContent v-show="editing || open" class="section-body" />
  </NodeViewWrapper>
</template>

<style scoped>
.section-block { margin-block: 1rem; border-block: 1px solid var(--line); padding-block: .5rem; }
.section-block input, .workspace .section-block button { width: 100%; text-align: left; font-weight: 600; }
.workspace .section-block button { display: flex; align-items: center; gap: .5rem; color: inherit; background: transparent; overflow-wrap: anywhere; }
.section-block svg { flex: none; }
[aria-expanded=true] svg { transform: rotate(90deg); }
.section-body { padding-inline-start: 1.5rem; }
</style>
