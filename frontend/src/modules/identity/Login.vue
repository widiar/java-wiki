<script setup lang="ts">
import { ref } from 'vue'
import { submit } from './session'

const emit = defineEmits<{ authenticated: [] }>()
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
    else if (result.status === 401) error.value = 'Nama pengguna atau kata sandi salah.'
    else error.value = 'Gagal masuk. Silakan coba lagi.'
  } catch {
    error.value = 'Koneksi ke server terputus. Silakan coba lagi.'
  } finally {
    password.value = ''
    busy.value = false
  }
}
</script>

<template>
  <main class="login">
    <form @submit.prevent="login">
      <div class="brand">
        <svg width="38" height="36" viewBox="0 0 80 72" aria-hidden="true">
          <path fill="#bbd9ff" d="M7 10Q27 6 40 17Q53 6 73 10V60Q54 55 40 66Q26 55 7 60Z"/>
          <path fill="#4787d9" d="M40 17Q53 6 73 10V60Q54 55 40 66Z"/>
          <path fill="#173f77" d="M51 4V34L58 28L65 34V4Z"/>
        </svg>
        DMS
      </div>
      <h1>Masuk ke DMS</h1>
      <p>Gunakan akun internal untuk membuka dokumentasi tim.</p>
      <label>Nama pengguna
        <input v-model="username" autocomplete="username" name="username" required maxlength="80" />
      </label>
      <label>Kata sandi
        <input v-model="password" type="password" autocomplete="current-password" name="password" required />
      </label>
      <p v-if="error" role="alert">{{ error }}</p>
      <button :disabled="busy">{{ busy ? 'Memeriksa…' : 'Masuk' }}</button>
    </form>
  </main>
</template>

<style scoped>
.login { display: grid; place-items: center; min-height: 100svh; padding: 1rem; background: #eef5ff; }
form { width: min(100%, 26rem); padding: clamp(1.5rem, 5vw, 2.5rem); background: white; border-radius: 1.25rem; box-shadow: 0 12px 42px #1a497712; }
.brand { display: flex; gap: .5rem; align-items: center; font-size: 1.25rem; font-weight: 750; }
h1 { margin: 2rem 0 .25rem; letter-spacing: -.04em; font-size: 1.8rem; }
p { margin: 0 0 1.75rem; color: #506783; }
label { display: block; font-weight: 600; font-size: .925rem; }
input, button { display: block; width: 100%; padding: .75rem; border-radius: .55rem; }
input { margin: .4rem 0 1.25rem; border: 1px solid #97abc2; font-weight: 400; }
button { background: #205bad; color: white; border: none; font-weight: 600; }
button:hover { background: #174989; }
[role="alert"] { color: #a42321; margin-bottom: 1rem; }
</style>
