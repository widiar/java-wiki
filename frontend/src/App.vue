<script setup lang="ts">
import { onMounted, ref } from 'vue'

const status = ref<'checking' | 'online' | 'offline'>('checking')
const labels = {
  checking: 'Memeriksa koneksi…',
  online: 'Terhubung ke server',
  offline: 'Server tidak dapat dijangkau',
}

async function checkConnection() {
  status.value = 'checking'
  try {
    const response = await fetch('/api/health', { cache: 'no-store', signal: AbortSignal.timeout(5000) })
    const connected = response.ok && (await response.json()).status === 'UP'
    status.value = connected ? 'online' : 'offline'
  } catch {
    status.value = 'offline'
  }
}

onMounted(checkConnection)
</script>

<template>
  <main>
    <svg width="80" height="72" viewBox="0 0 80 72" aria-hidden="true">
      <path fill="#bbd9ff" d="M7 10Q27 6 40 17Q53 6 73 10V60Q54 55 40 66Q26 55 7 60Z"/>
      <path fill="#4787d9" d="M40 17Q53 6 73 10V60Q54 55 40 66Z"/>
      <path fill="none" stroke="#183e71" stroke-width="3" stroke-linecap="round"
            d="M40 17V65M16 25Q23 24 31 28M16 35Q23 34 31 38"/>
      <path fill="#173f77" d="M51 4V34L58 28L65 34V4Z"/>
    </svg>
    <h1>Selamat datang di DMS</h1>
    <p>Ruang dokumentasi tim</p>
    <div role="status" :class="status">{{ labels[status] }}</div>
    <button v-if="status === 'offline'" @click="checkConnection">Coba lagi</button>
  </main>
</template>

<style>
body {
  margin: 0;
  background: #f5f9ff;
  color: #142e52;
  font: 1rem/1.5 system-ui, sans-serif;
}

main {
  box-sizing: border-box;
  min-height: 100svh;
  display: grid;
  place-items: center;
  align-content: center;
  padding: 2rem;
  text-align: center;
}

h1 {
  margin: 1.5rem 0 0;
  font-size: clamp(2rem, 5vw, 3rem);
  line-height: 1.15;
  letter-spacing: -0.04em;
}

p { margin: 0.75rem 0 2rem; color: #4b627f; font-size: 1.125rem; }
[role="status"] { font-size: 0.875rem; }
[role="status"]::before {
  content: '';
  display: inline-block;
  margin-right: 0.5rem;
  width: 0.55rem;
  height: 0.55rem;
  border-radius: 50%;
  background: #5985c1;
}
.online::before { background: #13805e; }
.offline::before { background: #bf452a; }
button {
  margin-top: 1rem;
  padding: 0.5rem 1rem;
  border: 0;
  border-radius: 0.5rem;
  background: #184f99;
  color: white;
  font: inherit;
  cursor: pointer;
}
</style>
