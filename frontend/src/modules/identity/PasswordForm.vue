<script setup lang="ts">
import { computed, ref } from 'vue'
import { api, message, RequestError } from '../wiki/api'

const props = defineProps<{ username: string; first?: boolean }>()
const emit = defineEmits<{ changed: []; cancel: [] }>()
const busy = defineModel<boolean>('busy', { default: false })
const current = ref('')
const password = ref('')
const confirm = ref('')
const error = ref('')
const problem = computed(() => {
  if (password.value && !password.value.trim()) return 'Password cannot be blank.'
  if (password.value.trim().toLowerCase() === props.username.toLowerCase()) return 'Choose a password different from your username.'
  if (current.value && password.value === current.value) return 'Choose a different password from your current one.'
  if (confirm.value && password.value !== confirm.value) return 'Passwords do not match.'
  return ''
})
const invalid = computed(() => (!props.first && !current.value.trim()) || !password.value || !confirm.value || !!problem.value)

async function change() {
  if (busy.value || invalid.value) return
  busy.value = true
  error.value = ''
  try {
    await api('account/password', 'POST', {
      ...(!props.first && { currentPassword: current.value }),
      password: password.value,
    })
    emit('changed')
  } catch (e) {
    error.value = e instanceof RequestError && e.status === 422 ? 'Current password is incorrect.' : message(e)
  } finally { busy.value = false }
}
</script>

<template>
  <form class="password-form" @submit.prevent="change">
    <p>Choose a password different from your username, <strong>{{ username }}</strong>. Sign in again on all devices after saving.</p>
    <label v-if="!first">Current password
      <input required autofocus type="password" autocomplete="current-password" v-model="current" @input="error = ''" />
    </label>
    <label>New password
      <input required :autofocus="first" type="password" autocomplete="new-password" v-model="password" />
    </label>
    <label>Confirm new password
      <input required type="password" autocomplete="new-password" v-model="confirm" />
    </label>
    <p v-if="problem || error" role="alert">{{ problem || error }}</p>
    <div class="dms-actions">
      <button type="button" @click="emit('cancel')" :disabled="busy">{{ first ? 'Sign out' : 'Cancel' }}</button>
      <button class="primary" :disabled="invalid || busy">{{ busy ? 'Saving…' : 'Save password' }}</button>
    </div>
  </form>
</template>

<style scoped>
form.password-form { display: grid; grid-template-columns: minmax(0, 1fr); gap: .85rem; }
p { margin: 0; overflow-wrap: anywhere; color: var(--muted); }
[role=alert] { border-left: 3px solid #dc5353; padding-left: .65rem; color: var(--ink); }
label { display: block; width: 100%; }
.dms-actions { margin-top: .25rem; flex-wrap: wrap; }
.password-form label input[type=password] { display: block; width: 100%; min-width: 0; margin: .4rem 0 0; }
</style>
