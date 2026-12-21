<script setup lang="ts">
import PasswordForm from '../identity/PasswordForm.vue'
import Modal from '../../shared/Modal.vue'
import { House, Search, KeyRound, Settings, LogOut, CircleUserRound } from '@lucide/vue'
import PageSearch from './PageSearch.vue'
import type { Item } from '../wiki/tree'
import { ref, onMounted, onUnmounted } from 'vue'
import './theme.css'

defineProps<{ username?: string; dirty?: boolean; pages?: Item[]; spaces?: {id:number;name:string}[]; active?: number }>()
defineEmits<{ logout: []; login: []; passwordChanged: [] }>()
const changingPassword = ref(false)
const menu = ref<'profile' | 'admin'>()
const actions = ref<HTMLElement>()
function closeMenu() {
  actions.value?.querySelector<HTMLButtonElement>('button[aria-expanded="true"]')?.focus()
  menu.value = undefined
}
function dismiss(event: Event) {
  if (!actions.value?.contains(event.target as Node)) menu.value = undefined
}
onMounted(() => {
  document.addEventListener('pointerdown', dismiss)
  document.addEventListener('focusin', dismiss)
})
onUnmounted(() => {
  document.removeEventListener('pointerdown', dismiss)
  document.removeEventListener('focusin', dismiss)
})
const savingPassword = ref(false)
const searching = ref(false)
function shortcut(event: KeyboardEvent) {
  if (!(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== 'k' || event.defaultPrevented ||
      document.querySelector('dialog[open]')) return
  event.preventDefault()
  searching.value = true
}
onMounted(() => window.addEventListener('keydown', shortcut))
onUnmounted(() => window.removeEventListener('keydown', shortcut))
const clamp = (n: number) => Math.min(480, Math.max(210, n))
const width = ref(clamp(Number(localStorage.getItem('dms-sidebar-width')) || 256))
function resize(n: number) {
  width.value = clamp(n)
  localStorage.setItem('dms-sidebar-width', String(width.value))
}
function drag(event: PointerEvent) {
  const target = event.currentTarget as HTMLElement
  if (target.hasPointerCapture(event.pointerId)) resize(event.clientX)
}
const expanded = ref(true)
const dark = ref(localStorage.getItem('dms-theme') === 'dark')
function toggleTheme() {
  dark.value = !dark.value
  localStorage.setItem('dms-theme', dark.value ? 'dark' : 'light')
}
</script>

<template>
  <div class="workspace" :data-theme="dark ? 'dark' : 'light'">
    <PageSearch v-if="searching" :pages="pages ?? []" :spaces="spaces ?? []" @close="searching=false" />
    <aside v-show="expanded" id="sidebar" :style="{ '--side-width': width + 'px' }">
      <div role="separator" tabindex="0" class="resize-side" aria-orientation="vertical" aria-label="Sidebar width"
        :aria-valuenow="width" aria-valuemin="210" aria-valuemax="480"
        @keydown.left.prevent="resize(width-16)" @keydown.right.prevent="resize(width+16)"
        @pointerdown.prevent="($event.currentTarget as HTMLElement).setPointerCapture($event.pointerId)" @pointermove="drag" />
      <strong class="wordmark">
        <svg width="32" height="32" viewBox="0 0 32 32" aria-hidden="true">
          <path fill="#a7ceff" d="M2 5Q8 3 16 8V29Q9 24 2 26Z"/>
          <path fill="#4382d2" d="M30 5Q24 3 16 8V29Q23 24 30 26Z"/>
          <path fill="currentColor" d="M20 2h6v13l-3-3-3 3Z"/>
        </svg>DMS
      </strong>
      <button class="search-pages" @click="searching=true"><Search :size="16" />Search<kbd>Ctrl K</kbd></button>
      <a href="#" class="home" :aria-current="active === 0 ? 'page' : undefined"><House :size="16" />Home</a>
      <nav aria-label="Main navigation">
        <slot name="sidebar" />
      </nav>
      <slot name="utilities" />
    </aside>
    <Modal v-if="username && changingPassword" class="password-dialog" title="Change password"
      :busy="savingPassword" @cancel="changingPassword = false">
      <template v-if="dirty">
        <p>Save or discard your wiki changes before changing your password. You will need to sign in again.</p>
        <div class="dms-actions"><button autofocus @click="changingPassword = false">Back to editor</button></div>
      </template>
      <PasswordForm v-else v-model:busy="savingPassword" :username="username"
        @changed="$emit('passwordChanged')" @cancel="changingPassword = false" />
    </Modal>
    <div class="pane">
      <header>
        <button aria-controls="sidebar" aria-label="Navigation panel" :aria-expanded="expanded" @click="expanded = !expanded">
          <svg width="20" height="20" viewBox="0 0 20 20" fill="none" stroke="currentColor" aria-hidden="true">
            <rect x="1.5" y="2.5" width="17" height="15" rx="2"/><path d="M7 3v14"/>
          </svg>
        </button>
        <nav aria-label="Breadcrumb"><slot name="breadcrumb">Home</slot></nav>
        <button class="theme" :aria-label="dark ? 'Use light theme' : 'Use dark theme'" @click="toggleTheme">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" aria-hidden="true">
            <g v-if="dark"><circle cx="12" cy="12" r="5"/><path d="M12 1v3m0 16v3M1 12h3m16 0h3M4 4l2 2m12 12 2 2M4 20l2-2M18 6l2-2"/></g>
            <path v-else d="M21 14A9.5 9.5 0 0 1 10 3a9.5 9.5 0 1 0 11 11Z"/>
          </svg>
        </button>
        <div v-if="username" ref="actions" class="header-actions" @keydown.esc="closeMenu">
          <template v-if="$slots.admin">
            <button aria-label="Admin" title="Admin" :aria-expanded="menu === 'admin'"
              @click="menu = menu === 'admin' ? undefined : 'admin'">
              <Settings :size="20" aria-hidden="true" />
            </button>
            <div v-if="menu === 'admin'" class="header-menu" role="group" aria-label="Administration" @click="closeMenu">
              <strong>Administration</strong>
              <slot name="admin" />
            </div>
          </template>
          <button aria-label="User profile" :title="username" :aria-expanded="menu === 'profile'"
            @click="menu = menu === 'profile' ? undefined : 'profile'">
            <CircleUserRound :size="22" aria-hidden="true" />
          </button>
          <div v-if="menu === 'profile'" class="header-menu" role="group" aria-label="Account">
            <strong>{{ username }}</strong>
            <button class="change-password" @click="closeMenu(); changingPassword = true">
              <KeyRound :size="16" aria-hidden="true" />Change password
            </button>
            <button @click="closeMenu(); $emit('logout')"><LogOut :size="16" aria-hidden="true" />Sign out</button>
          </div>
        </div>
        <button v-else class="primary sign-in" @click="$emit('login')">Sign in</button>
      </header>
      <main><slot /></main>
    </div>
  </div>
</template>

<style scoped>
.workspace .password-dialog { max-height: 90dvh; overflow: auto; }
header > button, .header-actions { flex:none; }
.header-actions { display:flex; align-items:center; gap:.25rem; position:relative; }
.header-actions > button[aria-expanded=true] { color:var(--accent); background:var(--tint); }
.header-menu {
  position:absolute; right:0; top:calc(100% + .5rem); z-index:100;
  width:min(15rem, calc(100vw - 2rem)); padding:.35rem; font-size:.9rem;
  background:var(--paper); border:1px solid var(--line); border-radius:.75rem; box-shadow:0 .6rem 1.6rem #08172f24;
}
.header-menu strong { display:block; padding:.55rem .65rem; overflow-wrap:anywhere; border-bottom:1px solid var(--line); margin-bottom:.25rem; }
.header-menu button, .header-menu :deep(a) {
  display:flex; align-items:center; gap:.65rem; width:100%; padding:.6rem .65rem;
  color:var(--ink); border-radius:.45rem; text-decoration:none;
}
.header-menu :deep(a:hover), .header-menu :deep(a[aria-current]), .header-menu button:hover { color:var(--accent); background:var(--tint); }
</style>
