<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Terminal } from '@xterm/xterm'
import { FitAddon } from '@xterm/addon-fit'
import '@xterm/xterm/css/xterm.css'
import { RotateCw, ShieldAlert } from '@lucide/vue'
import { api, message } from '../wiki/api'
import type { OpenTarget } from './ssh'

export type Ready = { id: string; label: string; host: string; port: number; home: string }
const props = defineProps<{ target: OpenTarget; host: string; port: number; active: boolean; ask?: boolean }>()
const emit = defineEmits<{ ready: [info: Ready]; closed: []; ask: [] }>()

const box = ref<HTMLElement>()
const problem = ref('')
const fingerprint = ref('')
const closed = ref(false)
const term = new Terminal({ cursorBlink: true, fontSize: 13, scrollback: 5000,
  fontFamily: 'ui-monospace, SFMono-Regular, Menlo, Consolas, monospace',
  theme: { background: '#0b0f14', foreground: '#d8dee9' } })
const fit = new FitAddon()
term.loadAddon(fit)
let socket: WebSocket | undefined
const encoder = new TextEncoder()
// Keeps the server's 2-minute idle timeout from closing live tabs; a dead browser stops pinging.
const ping = window.setInterval(() => send({ type: 'ping' }), 30_000)

function send(data: object) {
  if (socket?.readyState === WebSocket.OPEN) socket.send(JSON.stringify(data))
}
/**
 * Opens the terminal WebSocket and sends the open request with the terminal size.
 * Binary frames are terminal output; text frames are control messages (ready, error,
 * hostKeyChanged). Events from a replaced socket (after reconnect) are ignored.
 */
function connect() {
  problem.value = ''
  fingerprint.value = ''
  closed.value = false
  term.reset()
  term.write('Connecting to ' + props.host + '…\r\n')
  const ws = new WebSocket((location.protocol === 'https:' ? 'wss://' : 'ws://') + location.host + '/api/ssh/terminal')
  ws.binaryType = 'arraybuffer'
  socket = ws
  ws.onopen = () => ws.send(JSON.stringify({ ...props.target, cols: term.cols, rows: term.rows }))
  ws.onmessage = event => {
    if (socket !== ws) return
    if (event.data instanceof ArrayBuffer) return term.write(new Uint8Array(event.data))
    const control = JSON.parse(event.data)
    if (control.type === 'ready') {
      term.reset()
      emit('ready', control)
      if (props.active) term.focus()
    } else if (control.type === 'hostKeyChanged') {
      problem.value = 'The host key of ' + props.host + ':' + props.port + ' changed. This can mean a man-in-the-middle attack, or a reinstalled server.'
      fingerprint.value = control.fingerprint
    } else if (control.type === 'error') problem.value = control.message
  }
  ws.onclose = () => {
    if (socket !== ws) return
    closed.value = true
    term.write('\r\n\x1b[33m[Disconnected]\x1b[0m\r\n')
    emit('closed')
  }
}
/** Forgets the pinned host key and reconnects, so the new key is trusted. */
async function trust() {
  try {
    await api('ssh/host-keys?host=' + encodeURIComponent(props.host) + '&port=' + props.port, 'DELETE')
    connect()
  } catch (e) { problem.value = message(e) }
}

function resize() {
  if (!props.active || !box.value?.offsetWidth) return
  fit.fit()
}
const observer = new ResizeObserver(resize)
term.onData(data => {
  if (socket?.readyState !== WebSocket.OPEN) return
  // The server accepts binary frames up to 64 KB; large pastes go in 32 KB pieces.
  const bytes = encoder.encode(data)
  for (let i = 0; i < bytes.length; i += 32768) socket.send(bytes.subarray(i, i + 32768))
})
term.onResize(({ cols, rows }) => send({ type: 'resize', cols, rows }))
watch(() => props.active, async active => {
  if (!active) return
  await nextTick()
  resize()
  term.focus()
})
onMounted(() => {
  term.open(box.value!)
  observer.observe(box.value!)
  resize()
  connect()
})
onBeforeUnmount(() => {
  clearInterval(ping)
  observer.disconnect()
  const ws = socket
  socket = undefined
  ws?.close()
  term.dispose()
})
</script>

<template>
  <div class="ssh-terminal">
    <div class="frame"><div ref="box" class="screen" /></div>
    <div v-if="closed" class="ended" role="alert">
      <template v-if="fingerprint">
        <p><ShieldAlert :size="18" aria-hidden="true" />{{ problem }}</p>
        <p>New fingerprint: <code>{{ fingerprint }}</code></p>
        <button @click="trust"><ShieldAlert :size="16" aria-hidden="true" />Trust new key and reconnect</button>
      </template>
      <p v-else-if="problem">{{ problem }}</p>
      <button @click="ask ? emit('ask') : connect()"><RotateCw :size="16" aria-hidden="true" />Reconnect</button>
    </div>
  </div>
</template>

<style scoped>
.ssh-terminal { position: relative; flex: 1; min-width: 0; min-height: 0; display: flex; background: #0b0f14; }
/* FitAddon sizes to the parent's box, so padding lives on .frame, never on .screen. */
.frame { flex: 1; min-width: 0; min-height: 0; padding: .5rem .75rem; display: flex; }
.screen { flex: 1; min-width: 0; min-height: 0; overflow: hidden; }
.ended { position: absolute; inset: auto 1rem 1rem; display: flex; flex-wrap: wrap; align-items: center; gap: .6rem;
  padding: .8rem 1rem; border: 1px solid #3a4658; border-radius: .6rem; background: #161d27; color: #e6effc; }
.ended p { display: flex; gap: .4rem; align-items: center; flex-basis: 100%; margin: 0; overflow-wrap: anywhere; }
.ended code { font-size: .8rem; }
.workspace .ended button { color: #e6effc; border: 1px solid #3a4658; }
</style>
