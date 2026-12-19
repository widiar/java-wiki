<script setup lang="ts">
import { ref } from 'vue'
import { Save } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import { api, message } from '../wiki/api'
import type { SshSession } from './ssh'

const props = defineProps<{ session?: SshSession }>()
const emit = defineEmits<{ cancel: []; saved: [] }>()
const name = ref(props.session?.name ?? '')
const host = ref(props.session?.host ?? '')
const port = ref(props.session?.port ?? 22)
const username = ref(props.session?.username ?? '')
const savePassword = ref(props.session?.savedPassword ?? true)
const password = ref('')
const busy = ref(false)
const error = ref('')
// Editing a session that already stores a password may leave the field blank to keep it.
const keeps = () => !!props.session?.savedPassword

async function save() {
  if (busy.value) return
  busy.value = true
  error.value = ''
  const body = { name: name.value.trim(), host: host.value.trim(), port: Number(port.value), username: username.value.trim(),
    savePassword: savePassword.value, password: savePassword.value ? password.value : '' }
  try {
    if (props.session) await api('ssh/sessions/' + props.session.id, 'PUT', body)
    else await api('ssh/sessions', 'POST', body)
    emit('saved')
  } catch (e) { error.value = message(e) }
  finally { busy.value = false }
}
</script>

<template>
  <Modal :title="session ? 'Edit session' : 'New session'" :busy="busy" @cancel="emit('cancel')">
    <form class="ssh-form" @submit.prevent="save">
      <label>Name<input v-model="name" autofocus required maxlength="120" placeholder="web-01" /></label>
      <div class="pair">
        <label>Host<input v-model="host" required maxlength="253" pattern="[A-Za-z0-9][A-Za-z0-9.:_\-]*" placeholder="10.0.0.12" /></label>
        <label>Port<input v-model.number="port" type="number" min="1" max="65535" required /></label>
      </div>
      <label>Username<input v-model="username" required maxlength="128" autocomplete="off" /></label>
      <button type="button" class="ssh-switch" role="switch" :aria-checked="savePassword" @click="savePassword = !savePassword">
        Save password<span aria-hidden="true"></span>
      </button>
      <label v-if="savePassword">Password<input v-model="password" type="password" :required="!keeps()" autocomplete="new-password"
        :placeholder="keeps() ? 'Leave blank to keep the saved password' : ''" /></label>
      <p v-else class="hint">The password is asked on every connect to <code>{{ username || 'user' }}@{{ host || 'host' }}</code>.</p>
      <p v-if="error" role="alert">{{ error }}</p>
      <div class="dms-actions">
        <button type="button" :disabled="busy" @click="emit('cancel')">Cancel</button>
        <button class="primary" type="submit" :disabled="busy"><Save :size="16" aria-hidden="true" />Save</button>
      </div>
    </form>
  </Modal>
</template>

<style scoped>
.workspace form.ssh-form { display: grid; grid-template-columns: minmax(0, 1fr); gap: .5rem; }
.ssh-form label { display: block; font-size: .85rem; color: var(--muted); }
.ssh-form input { display: block; width: 100%; margin: .3rem 0 0; }
.pair { display: grid; grid-template-columns: minmax(0, 1fr) 6rem; gap: .6rem; }
.workspace .ssh-switch { display: flex; justify-content: space-between; align-items: center; padding: .45rem 0; font-size: .85rem; }
.ssh-switch span { width: 2.25rem; padding: .18rem; border-radius: 2rem; background: var(--muted); }
.ssh-switch span::before { content: ''; display: block; width: 1rem; height: 1rem; border-radius: 50%; background: white; }
.ssh-switch[aria-checked=true] span { background: #15804b; }
.ssh-switch[aria-checked=true] span::before { margin-left: auto; }
.hint { margin: 0; font-size: .85rem; color: var(--muted); }
.ssh-form .dms-actions { margin-top: .75rem; }
</style>
