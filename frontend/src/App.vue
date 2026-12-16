<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import GuestReader from './modules/wiki/GuestReader.vue'
import Wiki from './modules/wiki/Wiki.vue'
import Login from './modules/identity/Login.vue'
import { currentUser, submit } from './modules/identity/session'

const signingIn = ref(false)
const user = ref<string | null>()
const dirty = ref(false)
const failed = ref(false)

let generation = 0
function expire() {
  generation++
  dirty.value = false
  failed.value = false
  signingIn.value = false
  user.value = null
}
async function refresh() {
  const token = ++generation
  failed.value = false
  try {
    const account = await currentUser()
    if (token !== generation) return
    if (user.value !== account) dirty.value = false
    user.value = account
    if (user.value) signingIn.value = false
  } catch {
    if (token === generation) failed.value = true
  }
}
const logoutError = ref(false)

async function logout() {
  logoutError.value = false
  try {
    const result = await submit('/api/logout')
    if (!result.ok) throw new Error()
    expire()
  } catch {
    logoutError.value = true
  }
}

function checkTab() {
  if (user.value && document.visibilityState === 'visible') refresh()
}

onMounted(() => {
  refresh()
  window.addEventListener('session-expired', expire)
  window.addEventListener('pageshow', checkTab)
  window.addEventListener('session-check', checkTab)
  document.addEventListener('visibilitychange', checkTab)
})
onUnmounted(() => {
  generation++
  window.removeEventListener('session-expired', expire)
  window.removeEventListener('pageshow', checkTab)
  window.removeEventListener('session-check', checkTab)
  document.removeEventListener('visibilitychange', checkTab)
})
</script>

<template>
  <main v-if="failed && !user" role="alert">Server unavailable. <button @click="refresh">Try again</button></main>
  <main v-else-if="user === undefined" role="status">Checking session…</main>
  <GuestReader v-else-if="user === null && !signingIn" @login="signingIn = true" />
  <template v-else-if="user === null">
    <Login @authenticated="refresh" />
    <button aria-label="Return to public pages" class="back-public" @click="signingIn = false">Back to public pages</button>
  </template>
  <Wiki v-else :key="user" :username="user" @dirty="dirty = $event" @logout="logout">
    <p v-if="failed" role="alert">Cannot refresh session. <button @click="refresh">Retry</button></p>
    <p v-if="logoutError" role="alert">Sign out failed. Try again.</p>
  </Wiki>
</template>

<style>
.back-public { position: fixed; top: 1rem; left: 1rem; }
* { box-sizing: border-box; }
body { margin: 0; font: 1rem/1.5 system-ui, sans-serif; color: #142e52; }
input, button { font: inherit; }
button { cursor: pointer; }
:focus-visible { outline: 3px solid #3678c7; outline-offset: 3px; }
</style>
