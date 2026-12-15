<script setup lang="ts">
defineProps<{ page: { title: string; author: string } }>()
</script>

<template>
  <article>
    <h1>{{ page.title }}</h1>
    <small>Oleh {{ page.author }}</small>
  </article>
</template>
