<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Terminal, Copy, Check, LockKeyhole } from '@lucide/vue'

const props = defineProps<{ label: string; value?: string; heading?: boolean; command?: boolean; secret?: boolean; restricted?: boolean }>()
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
  <div class="infra-field" :class="{ secret, heading }">
    <button v-if="command" type="button" class="command" @click="copy">
      <component :is="status === 'Copied' ? Check : Terminal" :size="15" />{{ status || label }}
    </button>
    <span v-else-if="!heading">{{ label }}</span>
    <button v-if="restricted" type="button" data-blur :aria-label="'Admin access required for ' + label"><LockKeyhole :size="14" />••••••••••</button>
    <template v-else-if="!command">
      <button v-if="secret" type="button" class="reveal" :aria-label="(visible ? 'Hide ' : 'Reveal ') + label" :aria-pressed="visible" @click="toggle">
        <code :class="{ masked: !visible }">{{ visible ? value : '••••••••••' }}</code>
      </button>
      <code v-else>{{ value }}</code>
      <button type="button" :aria-label="'Copy ' + label" :title="'Copy ' + label" @click="copy">
        <component :is="status === 'Copied' ? Check : Copy" :size="15" />
      </button>
      <small v-if="status" role="status">{{ status }}</small>
    </template>
  </div>
</template>
<style scoped>
.infra-field { position: relative; display:flex; gap:.2rem; align-items:center; min-width:0; min-height:2rem; font-size:.81rem; }
.infra-field.heading { flex:1; }
.infra-field.heading code { font:600 .94rem/1.4 system-ui,sans-serif; }
.infra-field.secret { flex-wrap:wrap; gap:.05rem; align-content:start; }
.infra-field.secret span { width:100%; font-size:.75rem; }
.infra-field code:not(.masked) { color:var(--ink); text-shadow:none; }
.workspace .infra-field .reveal { min-width:0; max-width:calc(100% - 2rem); padding:.28rem 0; text-align:left; }
.infra-field span { margin-right:auto; color:var(--muted); }
.infra-field code { min-width:0; overflow-wrap:anywhere; white-space:pre-wrap; }
.masked { padding:0 .25rem; color:transparent; text-shadow:0 0 5px var(--ink),0 0 6px var(--ink); background:var(--tint); border-radius:.35rem; user-select:none; }
.workspace .infra-field button { padding:.35rem; color:var(--muted); }
.workspace .infra-field .command { color:var(--accent); padding:.35rem 0; font-size:.76rem; font-weight:600; }
.infra-field small { position:absolute; z-index:1; bottom:90%; right:0; color:var(--paper); background:var(--ink); padding:.15rem .45rem; border-radius:.3rem; }
</style>
