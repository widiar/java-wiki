<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import Wiki from './modules/wiki/Wiki.vue'
import Login from './modules/identity/Login.vue'
import { currentUser, submit } from './modules/identity/session'

const user = ref<string | null>()
const dirty = ref(false)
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
    dirty.value = false
    user.value = null
  } catch {
    logoutError.value = true
  }
}

function checkTab() {
  if (!dirty.value && user.value && document.visibilityState === 'visible') refresh()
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
  <Wiki v-else :username="user" @dirty="dirty = $event" @logout="logout">
    <p v-if="logoutError" role="alert">Gagal keluar. Coba lagi.</p>
  </Wiki>
</template>

<style>
* { box-sizing: border-box; }
body { margin: 0; font: 1rem/1.5 system-ui, sans-serif; color: #142e52; }
input, button { font: inherit; }
button { cursor: pointer; }
:focus-visible { outline: 3px solid #3678c7; outline-offset: 3px; }
</style>
