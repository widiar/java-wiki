<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ChevronLeft, ChevronRight } from '@lucide/vue'
import Field from './InfrastructureField.vue'
import { ipList } from './ipList'

const props = defineProps<{ ip: string }>()
const list = computed(() => ipList(props.ip))
const offset = ref(0)
const pageSize = 8
const end = computed(() => Math.min(offset.value + pageSize, list.value.count))
watch(() => props.ip, () => { offset.value = 0 })
</script>
<template>
  <div v-if="list.count > pageSize" class="ip-pages">
    <small>{{ ip }}</small>
    <button type="button" aria-label="Previous IPs" :disabled="!offset" @click="offset -= pageSize"><ChevronLeft :size="15" /></button>
    <small aria-live="polite">{{ offset + 1 }}–{{ end }} / {{ list.count }}</small>
    <button type="button" aria-label="Next IPs" :disabled="end === list.count" @click="offset += pageSize"><ChevronRight :size="15" /></button>
  </div>
  <Field v-for="n in end - offset" :key="offset + n" label="IP" :value="list.at(offset + n - 1)" />
</template>
<style scoped>
.ip-pages { display:flex; align-items:center; flex-wrap:wrap; color:var(--muted); gap:.25rem; font-size:.88rem; }
.ip-pages small:first-child { margin-right:auto; }
.ip-pages button { padding:.25rem; }
</style>
