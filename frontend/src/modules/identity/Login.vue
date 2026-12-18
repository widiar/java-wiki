<script setup lang="ts">
import { ref } from 'vue'
import { ArrowLeft } from '@lucide/vue'
import { submit } from './session'

defineProps<{ passwordChanged?: boolean }>()
const emit = defineEmits<{ authenticated: []; back: [] }>()
const dark = localStorage.getItem('dms-theme') === 'dark'
const username = ref('')
const password = ref('')
const error = ref('')
const busy = ref(false)

async function login() {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    const result = await submit('/api/login', new URLSearchParams({
      username: username.value.trim(),
      password: password.value,
    }))
    if (result.status === 204) emit('authenticated')
    else if (result.status === 401) error.value = 'Invalid username or password.'
    else error.value = 'Sign in failed. Try again.'
  } catch {
    error.value = 'Connection lost. Try again.'
  } finally {
    password.value = ''
    busy.value = false
  }
}
</script>

<template>
  <main class="login" :data-theme="dark ? 'dark' : 'light'">
    <button type="button" class="back" @click="emit('back')"><ArrowLeft :size="18" aria-hidden="true" />Back to public pages</button>
    <form @submit.prevent="login">
      <div class="brand">
        <svg width="38" height="36" viewBox="0 0 80 72" aria-hidden="true">
          <path fill="#bbd9ff" d="M7 10Q27 6 40 17Q53 6 73 10V60Q54 55 40 66Q26 55 7 60Z"/>
          <path fill="#4787d9" d="M40 17Q53 6 73 10V60Q54 55 40 66Z"/>
          <path fill="#173f77" d="M51 4V34L58 28L65 34V4Z"/>
        </svg>
        DMS
      </div>
      <h1>Sign in to DMS</h1>
      <p v-if="passwordChanged" role="status">Password changed. Sign in with your new password.</p>
      <p v-else>Use your internal account to access team documentation.</p>
      <label>Username
        <input v-model="username" autocomplete="username" name="username" required maxlength="80" />
      </label>
      <label>Password
        <input v-model="password" type="password" autocomplete="current-password" name="password" required />
      </label>
      <p v-if="error" role="alert">{{ error }}</p>
      <button :disabled="busy">{{ busy ? 'Signing in…' : 'Sign in' }}</button>
    </form>
  </main>
</template>

<style scoped>
.login { --bg: #eef5ff; --card: white; --ink: #142e52; --muted: #506783; --line: #97abc2; --accent: #205bad; --accent-hover: #174989; --tint: #deecff;
  display: grid; place-items: center; min-height: 100svh; padding: 1rem; background: var(--bg); color: var(--ink); }
.login[data-theme=dark] { color-scheme: dark; --bg: #121b29; --card: #172437; --ink: #e6effc; --muted: #b1c1d8; --line: #304259; --accent: #abd2ff; --accent-hover: #cfe5ff; --tint: #213f65; }
form { width: min(100%, 26rem); padding: clamp(1.5rem, 5vw, 2.5rem); background: var(--card); border-radius: 1.25rem; box-shadow: 0 12px 42px #1a497712; }
.login .back { position: fixed; top: 1rem; left: 1rem; display: flex; align-items: center; gap: .4rem; width: auto; padding: .5rem .9rem;
  background: var(--card); color: var(--accent); border: 1px solid var(--line); border-radius: 999px; font-weight: 600; }
.login .back:hover { background: var(--tint); }
.brand { display: flex; gap: .5rem; align-items: center; font-size: 1.25rem; font-weight: 750; }
h1 { margin: 2rem 0 .25rem; letter-spacing: -.04em; font-size: 1.8rem; }
p { margin: 0 0 1.75rem; color: var(--muted); }
label { display: block; font-weight: 600; font-size: .925rem; }
input, button { display: block; width: 100%; padding: .75rem; border-radius: .55rem; }
input { margin: .4rem 0 1.25rem; border: 1px solid var(--line); background: var(--card); color: var(--ink); font-weight: 400; }
button { background: var(--accent); color: var(--card); border: none; font-weight: 600; }
button:hover { background: var(--accent-hover); }
[role="alert"] { color: #a42321; margin-bottom: 1rem; }
</style>
