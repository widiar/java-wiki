<script setup lang="ts">
import { ref } from 'vue'
import { MarkViewContent, markViewProps } from '@tiptap/vue-3'
import { Check, Copy, AlertCircle } from '@lucide/vue'
import { useCopy } from './useCopy'

defineProps(markViewProps)
const wrapper = ref<HTMLElement>()
const { copy, status } = useCopy()
function copyBlur() {
  const text = wrapper.value?.querySelector('[data-blur]')?.textContent
  if (text) void copy(text)
}
</script>
<template>
  <span ref="wrapper">
    <MarkViewContent data-blur role="button" tabindex="0" aria-label="Reveal hidden text" />
    <button type="button" class="copy-blur" contenteditable="false" :title="status || 'Copy hidden text'"
      :aria-label="status || 'Copy hidden text'" @click.stop="copyBlur">
      <component :is="status === 'Copied' ? Check : status ? AlertCircle : Copy" :size="15" />
    </button>
  </span>
</template>
<style scoped>
.workspace .copy-blur { display:inline-flex; vertical-align:middle; color:inherit; padding:.25rem; margin-left:.12rem; }
.tiptap[contenteditable=true] .copy-blur { display:none; }
</style>
