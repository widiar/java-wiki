<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Copy, Eye, EyeOff, Check, LockKeyhole } from '@lucide/vue'

const props = defineProps<{ label: string; value?: string; heading?: boolean; secret?: boolean; restricted?: boolean }>()
const visible = ref(false)
const status = ref('')
let hiding: number | undefined
let feedback: number | undefined
function hide() {
  clearTimeout(hiding)
  visible.value = false
}
function toggle() {
  if (visible.value) return hide()
  visible.value = true
  hiding = window.setTimeout(hide, 15000)
}
watch(() => props.value, hide)
onMounted(() => document.addEventListener('visibilitychange', hide))
onBeforeUnmount(() => {
  document.removeEventListener('visibilitychange', hide)
  hide()
  clearTimeout(feedback)
})
async function copy() {
  if (props.restricted || !props.value) return
  try {
    if (navigator.clipboard) await navigator.clipboard.writeText(props.value)
    else {
      // Clipboard API is unavailable on some intranet hosts.
      const input = document.createElement('textarea')
      input.style.cssText = 'position:fixed;opacity:0;pointer-events:none'
      input.value = props.value
      const previous = document.activeElement
      document.body.append(input)
      try {
        input.select()
        if (!document.execCommand('copy')) throw new Error()
      } finally {
        input.remove()
        if (previous instanceof HTMLElement) previous.focus()
      }
    }
    status.value = 'Copied'
  } catch { status.value = 'Copy unavailable' }
  clearTimeout(feedback)
  feedback = window.setTimeout(() => { status.value = '' }, 2000)
}
</script>
<template>
  <div class="infra-field" :class="{ heading }">
    <span v-if="!heading">{{ label }}</span>
    <button v-if="restricted" type="button" data-blur :aria-label="'Admin access required for ' + label"><LockKeyhole :size="14" />••••••••••</button>
    <template v-else>
      <code :class="{ masked: secret && !visible }">{{ secret && !visible ? '••••••••••' : value }}</code>
      <button v-if="secret" type="button" :aria-label="(visible ? 'Hide ' : 'Reveal ') + label" :aria-pressed="visible" @click="toggle">
        <component :is="visible ? EyeOff : Eye" :size="15" />
      </button>
      <button type="button" :aria-label="'Copy ' + label" :title="'Copy ' + label" @click="copy">
        <component :is="status === 'Copied' ? Check : Copy" :size="15" />
      </button>
      <small v-if="status" role="status">{{ status }}</small>
    </template>
  </div>
</template>
<style scoped>
.infra-field { position: relative; display:flex; gap:.2rem; align-items:center; min-width:0; min-height:2.15rem; font-size:.84rem; }
.infra-field.heading { flex:1; min-height:0; }
.infra-field.heading code { font:600 1rem/1.4 system-ui,sans-serif; }
.infra-field span { margin-right:auto; color:var(--muted); }
.infra-field code { min-width:0; overflow-wrap:anywhere; white-space:pre-wrap; }
.masked { padding:0 .4rem; color:transparent; text-shadow:0 0 5px var(--ink),0 0 6px var(--ink); background:var(--tint); border-radius:.35rem; user-select:none; }
.workspace .infra-field button { padding:.35rem; color:var(--muted); }
.infra-field small { position:absolute; z-index:1; bottom:90%; right:0; color:var(--paper); background:var(--ink); padding:.15rem .45rem; border-radius:.3rem; }
</style>
