<script setup lang="ts">
import { onMounted, ref } from 'vue'
const props = defineProps<{ x: number; y: number }>()
/** cancel: Escape pressed; close: focus moved elsewhere. */
const emit = defineEmits<{ cancel: []; close: [] }>()
const box = ref<HTMLElement>()
onMounted(() => {
  const el = box.value!
  el.style.left = Math.max(4, Math.min(props.x, innerWidth - el.offsetWidth - 8)) + 'px'
  el.style.top = Math.max(4, Math.min(props.y, innerHeight - el.offsetHeight - 8)) + 'px'
  ;(el.querySelector<HTMLElement>('button:enabled') ?? el).focus({ preventScroll: true })
})
</script>

<template>
  <div ref="box" class="context-menu" role="group" tabindex="-1" @contextmenu.prevent @mousedown.prevent
    @keydown.esc="emit('cancel')" @focusout="!box?.contains($event.relatedTarget as Node) && emit('close')">
    <slot />
  </div>
</template>

<style scoped>
.context-menu { position: fixed; z-index: 100; display: grid; min-width: 13rem; padding: .3rem; outline: 0;
  border: 1px solid var(--line); border-radius: .65rem; background: var(--paper); color: var(--ink); box-shadow: 0 6px 24px #0004; }
.workspace .context-menu :slotted(button) { gap: .6rem; padding: .55rem .7rem; }
</style>
