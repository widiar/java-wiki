<script setup lang="ts">
import { pageHref, type Item } from './tree'
defineProps<{ pages: Item[]; parent: number | null; active?: number }>()
</script>

<template>
  <ul class="page-list">
    <li v-for="item in pages.filter(p => p.parent === parent)" :key="item.id">
      <a :href="pageHref(item)" :aria-current="active === item.id ? 'page' : undefined">{{ item.title }}</a>
      <Tree v-if="pages.some(p => p.parent === item.id)" :pages="pages" :parent="item.id" :active="active" />
    </li>
  </ul>
</template>

<style>
.page-list { list-style: none; padding: 0; margin: .4rem 0; }
.page-list .page-list { margin-left: .5rem; border-left: 1px solid var(--line); padding-left: .65rem; }
.page-list a { display: block; text-decoration: none; padding: .3rem; border-radius: .3rem; }
.page-list a:hover, .page-list a[aria-current] { background: var(--tint); }
</style>
