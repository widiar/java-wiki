<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import Spaces from './modules/wiki/Spaces.vue'
import Shell from './modules/platform/Shell.vue'
import Login from './modules/identity/Login.vue'
import { currentUser, submit } from './modules/identity/session'

const user = ref<string | null>()
const failed = ref(false)

async function refresh() {
  failed.value = false
  try {
    user.value = await currentUser()
  } catch {
    failed.value = true
  }
}
const logoutError = ref(false)

async function logout() {
  logoutError.value = false
  try {
    const result = await submit('/api/logout')
    if (!result.ok) throw new Error()
    user.value = null
  } catch {
    logoutError.value = true
  }
}

function checkTab() {
  if (user.value && document.visibilityState === 'visible') refresh()
}

onMounted(() => {
  refresh()
  document.addEventListener('visibilitychange', checkTab)
})
onUnmounted(() => document.removeEventListener('visibilitychange', checkTab))
</script>

<template>
  <main v-if="failed" role="alert">Server tidak dapat dijangkau. <button @click="refresh">Coba lagi</button></main>
  <main v-else-if="user === undefined" role="status">Memeriksa sesi…</main>
  <Login v-else-if="user === null" @authenticated="refresh" />
  <Shell v-else :username="user" @logout="logout">
    <template #sidebar><Spaces /></template>
    <h1>Selamat datang, {{ user }}</h1>
    <p>Ruang dokumentasi tim</p>
    <p v-if="logoutError" role="alert">Gagal keluar. Coba lagi.</p>
  </Shell>
</template>

<style>
* { box-sizing: border-box; }
body { margin: 0; font: 1rem/1.5 system-ui, sans-serif; color: #142e52; }
input, button { font: inherit; }
button { cursor: pointer; }
:focus-visible { outline: 3px solid #3678c7; outline-offset: 3px; }
</style>
