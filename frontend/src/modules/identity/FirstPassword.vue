<script setup lang="ts">
import PasswordForm from './PasswordForm.vue'
defineProps<{ username: string }>()
defineEmits<{ changed: []; logout: [] }>()
const dark = localStorage.getItem('dms-theme') === 'dark'
</script>
<template>
  <div class="workspace password-page" :data-theme="dark ? 'dark':'light'">
    <section>
      <h1>Change your password</h1>
      <PasswordForm first :username="username" @changed="$emit('changed')" @cancel="$emit('logout')" />
    </section>
  </div>
</template>
<style scoped>
.password-page { align-items:center; justify-content:center; }
.password-page section { padding:clamp(1rem,5vw,2rem); background:var(--panel); border:1px solid var(--line); border-radius:1rem; width:min(94vw,28rem); }
h1 { margin:0 0 1rem; font-size:1.5rem; }
</style>
