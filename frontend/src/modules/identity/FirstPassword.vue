<script setup lang="ts">
import { computed, ref } from 'vue'
import { api, message } from '../wiki/api'
const props = defineProps<{username:string}>()
const emit = defineEmits<{changed:[];logout:[]}>()
const password = ref('')
const confirm = ref('')
const busy = ref(false)
const error = ref('')
const invalid = computed(() => !password.value.trim() ||
  password.value.trim().toLowerCase() === props.username.toLowerCase() || password.value !== confirm.value)
async function change() {
  if (busy.value || invalid.value) return
  busy.value = true
  try {
    await api('account/password','POST',{password:password.value})
    emit('changed')
  } catch (e) { error.value = message(e) }
  finally { busy.value = false }
}
const dark = localStorage.getItem('dms-theme') === 'dark'
</script>
<template>
  <div class="workspace password-page" :data-theme="dark ? 'dark':'light'">
    <form @submit.prevent="change">
      <h1>Change your password</h1>
      <p>Choose a password different from your username, <strong>{{ username }}</strong>. Sign in again after saving.</p>
      <label>New password<input type="password" required autofocus v-model="password" autocomplete="new-password"/></label>
      <label>Confirm new password<input type="password" required v-model="confirm" autocomplete="new-password"/></label>
      <p v-if="confirm && password!==confirm" role="alert">Passwords do not match.</p>
      <p v-if="error" role="alert">{{ error }}</p>
      <div class="dms-actions">
        <button type="button" @click="emit('logout')" :disabled="busy">Sign out</button>
        <button class="primary" :disabled="invalid || busy">Save password</button>
      </div>
    </form>
  </div>
</template>
<style scoped>
.password-page { align-items:center; justify-content:center; }
.password-page form {
  display:grid; grid-template-columns:minmax(0,1fr); gap:1rem;
  padding:clamp(1rem,5vw,2rem); background:var(--panel); border:1px solid var(--line); border-radius:1rem; width:min(94vw,28rem); }
h1, p { margin:0; overflow-wrap:anywhere; }
h1 { font-size:1.5rem; }
label { display:block; width:100%; }
.dms-actions { margin-top:.25rem; flex-wrap:wrap; }
input { display:block; width:100%; min-width:0; margin:.4rem 0 0; }
</style>
