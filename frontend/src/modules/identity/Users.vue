<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { UserPlus, Pencil } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import Select from '../../shared/Select.vue'
import { api, message, RequestError } from '../wiki/api'
import type { Account } from './session'
const props = defineProps<{username:string}>()
type User = Account & {id:number; enabled:boolean; version:number}
const users = ref<User[]>([])
const draft = ref<User>()
const reset = ref(false)
const busy = ref(false)
const error = ref('')
const roles = [{value:'ADMIN',label:'Admin'},{value:'KLA',label:'KLA'}] as const
function edit(user?:User) {
  draft.value = user ? {...user} : {id:0,name:'',username:'',role:'KLA',enabled:true,version:0,mustChange:true}
  reset.value = false
  error.value = ''
}
async function load() {
  busy.value = true
  try { users.value = await api('users') }
  catch (e) { error.value = message(e) }
  finally { busy.value = false }
}
async function save() {
  if (!draft.value || busy.value) return
  const {id,name,username,role,enabled,version} = draft.value
  const self = users.value.some(u => u.id===id && u.username===props.username)
  busy.value = true
  error.value = ''
  try {
    await api(id ? 'users/'+id : 'users',id ? 'PUT':'POST',{name,username,role,enabled,version,reset:reset.value})
    draft.value = undefined
    if (self) window.dispatchEvent(new Event('session-expired'))
    else await load()
  } catch (e) {
    error.value = e instanceof RequestError && e.status===422 ? 'Keep at least one active admin with a permanent password.'
      : e instanceof RequestError && e.status===409 ? 'Username already taken or account changed. Reload and try again.' : message(e)
  } finally { busy.value = false }
}
onMounted(load)
</script>
<template>
  <section class="users">
    <div class="users-head">
      <h1>Users</h1>
      <button class="primary" :disabled="busy" @click="edit()"><UserPlus :size="17"/>New user</button>
    </div>
    <p v-if="error && !draft" role="alert">{{ error }}</p>
    <div class="users-list">
      <table>
        <thead><tr><th>Name</th><th>Username</th><th>Role</th><th>Status</th><th>Actions</th></tr></thead>
        <tbody><tr v-for="u in users" :key="u.id">
          <td>{{ u.name }}</td><td>{{ u.username }}</td><td>{{ u.role }}</td>
          <td>{{ !u.enabled ? 'Disabled' : u.mustChange ? 'Password change required' : 'Active' }}</td>
          <td><button :aria-label="'Edit '+u.username" @click="edit(u)"><Pencil :size="16"/>Edit</button></td>
        </tr></tbody>
      </table>
    </div>
    <Modal v-if="draft" class="user-dialog" :title="draft.id ? 'Edit user' : 'New user'" :busy="busy" @cancel="draft=undefined; error=''">
      <form class="user-form" @submit.prevent="save">
        <label>Name<input required maxlength="160" v-model.trim="draft.name" autofocus/></label>
        <label>Username<input required maxlength="80" autocomplete="off" v-model.trim="draft.username"/></label>
        <div class="role-field">
          <span>Role</span>
          <Select label="Role" :options="roles" v-model="draft.role"/>
        </div>
        <div class="account-status">
          <span id="active-account-label">Active account</span>
          <button type="button" role="switch" aria-labelledby="active-account-label"
            :aria-checked="draft.enabled" :disabled="busy" @click="draft.enabled = !draft.enabled">
            <span aria-hidden="true"></span>
          </button>
        </div>
        <label v-if="draft.id && !draft.mustChange"><input type="checkbox" v-model="reset"/> Reset password to username</label>
        <p v-if="draft.mustChange || reset">The initial password is the username. The user must change it on first sign-in.</p>
        <p v-if="draft.id">Saving signs this user out on all devices.</p>
        <p v-if="error" role="alert">{{ error }}</p>
        <div class="dms-actions">
          <button type="button" :disabled="busy" @click="draft=undefined; error=''">Cancel</button>
          <button class="primary" :disabled="busy || !draft.name || !draft.username">{{ draft.id ? 'Save changes':'Create user' }}</button>
        </div>
      </form>
    </Modal>
  </section>
</template>
<style scoped>
.users-head { display:flex; align-items:center; justify-content:space-between; }
.users-list { overflow:auto; border:1px solid var(--line); border-radius:.8rem; }
table { width:100%; border-spacing:0; text-align:left; }
thead { background:var(--panel); }
th,td { padding:.8rem; border-bottom:1px solid var(--line); min-width:7rem; }
form.user-form { display:grid; grid-template-columns:minmax(0,1fr); gap:1rem; width:100%; }
.role-field { display:grid; grid-template-columns:minmax(0,1fr); gap:.4rem; }
.role-field :deep(.dms-select) { width:100%; min-width:0; }
.account-status { display:flex; align-items:center; justify-content:space-between; gap:1rem; }
.account-status button[role=switch] {
  display:flex; width:2.8rem; height:1.6rem; padding:.2rem; border-radius:1rem;
  background:var(--muted); transition:background .15s;
}
.account-status button[role=switch][aria-checked=true] { background:#2563ce; }
.account-status button span {
  width:1.2rem; height:1.2rem; border-radius:50%; background:#fff;
  box-shadow:0 1px 3px #0003; transition:transform .15s;
}
.account-status [aria-checked=true] span { transform:translateX(1.2rem); }
@media (prefers-reduced-motion:reduce) {
  .account-status button[role=switch], .account-status button span { transition:none; }
}
form p { margin:0; font-size:.9rem; color:var(--muted); }
form [role=alert] { color:var(--ink); border-left:3px solid #da4646; padding-left:.5rem; }
.user-dialog { max-height:90dvh; overflow:auto; }
</style>
