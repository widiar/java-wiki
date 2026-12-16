<script setup lang="ts">
import { onUnmounted, ref, watch } from 'vue'
const props = defineProps<{ text: string }>()
const emit = defineEmits<{ clear: [] }>()
const visible = ref(false)
let timer: ReturnType<typeof setTimeout>
watch(() => props.text, text => {
  clearTimeout(timer)
  visible.value = !!text
  timer = setTimeout(() => emit('clear'), 4000)
}, { immediate: true })
onUnmounted(() => clearTimeout(timer))
</script>
<template><div v-if="visible" role="status" class="toast">{{ text }}</div></template>
<style scoped>
.toast { position: fixed; bottom: 1rem; right: 1rem; background: var(--ink); color: var(--paper); border-radius: .6rem; padding: 1rem; }
</style>
