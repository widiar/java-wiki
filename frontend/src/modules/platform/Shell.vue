<script setup lang="ts">
import { ref } from 'vue'
import './theme.css'

defineProps<{ username?: string }>()
defineEmits<{ logout: []; login: [] }>()
const expanded = ref(true)
const dark = ref(localStorage.getItem('dms-theme') === 'dark')
function toggleTheme() {
  dark.value = !dark.value
  localStorage.setItem('dms-theme', dark.value ? 'dark' : 'light')
}
</script>

<template>
  <div class="workspace" :data-theme="dark ? 'dark' : 'light'">
    <aside v-show="expanded" id="sidebar">
      <strong class="wordmark">
        <svg width="32" height="32" viewBox="0 0 32 32" aria-hidden="true">
          <path fill="#a7ceff" d="M2 5Q8 3 16 8V29Q9 24 2 26Z"/>
          <path fill="#4382d2" d="M30 5Q24 3 16 8V29Q23 24 30 26Z"/>
          <path fill="currentColor" d="M20 2h6v13l-3-3-3 3Z"/>
        </svg>DMS
      </strong>
      <nav aria-label="Main navigation">
        <a href="#" class="home">Home</a>
        <slot name="sidebar" />
      </nav>
      <footer v-if="username">
        <span class="avatar">{{ username.charAt(0).toUpperCase() }}</span>
        <span>{{ username }}</span>
        <button @click="$emit('logout')">Sign out</button>
      </footer>
      <footer v-else><button class="primary" @click="$emit('login')">Sign in</button></footer>
    </aside>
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
      </header>
      <main><slot /></main>
    </div>
  </div>
</template>
