<script setup lang="ts">
import { computed, ref } from 'vue'
const props = defineProps<{ columns: { name: string; type: string }[] }>()
const selected = defineModel<string[]>({required:true})
const search = ref('')
const matches = computed(() => props.columns.filter(c => c.name.toLowerCase().includes(search.value.trim().toLowerCase())))
</script>
<template>
  <section class="export-fields">
    <div class="field-tools">
      <strong>Fields · {{ selected.length }}/{{ columns.length }}</strong>
      <button type="button" @click="selected = columns.map(c => c.name)">Select all</button>
      <button type="button" @click="selected = []">Clear</button>
    </div>
    <input type="search" v-model="search" aria-label="Search fields" placeholder="Search fields" />
    <div class="field-list">
      <label v-for="column in matches" :key="column.name">
        <input type="checkbox" v-model="selected" :value="column.name" />
        <span>{{ column.name }}</span><small>{{ column.type }}</small>
      </label>
      <p v-if="!matches.length">No matching fields.</p>
    </div>
  </section>
</template>
<style scoped>
.field-tools { display:flex; align-items:center; gap:.5rem; }
.field-tools strong { margin-right:auto; }
.field-list { display:grid; grid-template-columns:repeat(auto-fit,minmax(min(100%,18rem),1fr)); max-height:13rem; overflow:auto; }
.field-list label {
  display:grid; grid-template-columns:1rem minmax(0,1fr) auto; align-items:center; gap:.65rem;
  min-width:0; padding:.65rem; cursor:pointer; border-radius:.4rem;
}
.field-list input[type=checkbox] { width:1rem; height:1rem; margin:0; padding:0; accent-color:var(--accent); }
.field-list span { overflow-wrap:anywhere; }
.field-list label:has(:checked) { background:var(--tint); }
.field-list small { white-space:nowrap; max-width:9rem; overflow:hidden; text-overflow:ellipsis; }
.field-list label:hover { background:var(--tint); }
.field-list small { margin-left:auto; color:var(--muted); }
</style>
