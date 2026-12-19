<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import GuestReader from './modules/wiki/GuestReader.vue'
import Wiki from './modules/wiki/Wiki.vue'
import Login from './modules/identity/Login.vue'
import FirstPassword from './modules/identity/FirstPassword.vue'
import { currentUser, submit, type Account } from './modules/identity/session'

const passwordChanged = ref(false)
function afterPasswordChange() {
  expire()
  passwordChanged.value = true
  signingIn.value = true
}
const signingIn = ref(false)
const user = ref<Account | null>()
const dirty = ref(false)
const failed = ref(false)

let generation = 0
/** Drops the signed-in state (logout, 401, password change). Bumping `generation` discards in-flight session checks. */
function expire() {
  generation++
  passwordChanged.value = false
  dirty.value = false
  failed.value = false
  signingIn.value = false
  user.value = null
}
/** Re-reads the session; only the newest call may apply its result. */
async function refresh() {
  const token = ++generation
  failed.value = false
  try {
    const account = await currentUser()
    if (token !== generation) return
    if (user.value?.username !== account?.username || user.value?.role !== account?.role) dirty.value = false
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

/** Re-checks the session when a signed-in tab becomes visible again or a request got 403. */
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
  <Login v-else-if="user === null" :password-changed="passwordChanged" @authenticated="passwordChanged=false; refresh()" @back="passwordChanged=false; signingIn = false" />
  <FirstPassword v-else-if="user.mustChange" :username="user.username" @changed="afterPasswordChange" @logout="logout" />
  <GuestReader v-else-if="user.role !== 'ADMIN'" :key="user.username+user.role" :account="user" @password-changed="afterPasswordChange" @logout="logout" />
  <Wiki v-else :key="user.username" :username="user.username" @password-changed="afterPasswordChange" @dirty="dirty = $event" @logout="logout">
    <p v-if="failed" role="alert">Cannot refresh session. <button @click="refresh">Retry</button></p>
  </Wiki>
  <p v-if="logoutError" role="alert">Sign out failed. Try again.</p>
</template>

<style>
html:has(dialog[open]) { overflow: hidden; }
* { box-sizing: border-box; }
body { margin: 0; font: 1rem/1.5 system-ui, sans-serif; color: #142e52; }
input, button { font: inherit; }
button { cursor: pointer; }
:focus-visible { outline: 3px solid #3678c7; outline-offset: 3px; }
</style>
