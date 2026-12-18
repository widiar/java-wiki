<script setup lang="ts">
import { computed } from 'vue'
import { Plus, X } from '@lucide/vue'
import Select from '../../shared/Select.vue'
const props = defineProps<{ columns: { name: string }[] }>()
type Join = 'AND' | 'OR'
const filters = defineModel<{field:string; operator:string; value:string; join?:Join}[]>({required:true})
const fields = computed(() => props.columns.map(c => ({value:c.name,label:c.name})))
const operators = Object.entries({
  EQUAL:'Equal', LIKE:'Like', GT:'Greater than', LT:'Less than',
  GTE:'Greater than or equal to', LTE:'Less than or equal to',
}).map(([value,label]) => ({value,label}))
const joins = (['AND','OR'] as const).map(value => ({value,label:value}))
function add(join?:Join) {
  filters.value = [...filters.value,{field:props.columns[0].name, operator:'EQUAL', value:'', ...(join ? {join} : {})}]
}
function remove(index:number) {
  const remaining = filters.value.filter((_,i)=>i!==index)
  if (remaining.length) delete remaining[0].join
  filters.value = remaining
}
</script>
<template>
  <section class="export-filters">
    <div class="filter-tools">
      <strong>Filters</strong>
      <button v-if="!filters.length" type="button" :disabled="!columns.length" @click="add()"><Plus :size="16"/>Add filter</button>
      <template v-else>
        <button v-for="op in joins" :key="op.value" type="button" @click="add(op.value)"><Plus :size="16"/>{{ op.label }} filter</button>
      </template>
    </div>
    <div v-for="(filter,i) in filters" :key="i" class="filter-row">
      <Select v-if="i" v-model="filter.join" :label="'Join '+(i+1)" :options="joins" />
      <span v-else>Where</span>
      <Select searchable v-model="filter.field" :label="'Filter field '+(i+1)" :options="fields" />
      <Select v-model="filter.operator" :label="'Operator '+(i+1)" :options="operators" />
      <input v-model="filter.value" :aria-label="'Filter value '+(i+1)" placeholder="Value" />
      <button type="button" :aria-label="'Remove filter '+(i+1)" @click="remove(i)"><X :size="16"/></button>
    </div>
  </section>
</template>
<style scoped>
.filter-tools { display:flex; gap:.5rem; align-items:center; flex-wrap:wrap; }
.filter-tools strong { margin-right:auto; }
.filter-row { display:grid; grid-template-columns:6rem 1fr 16rem 1fr auto; gap:.6rem; align-items:center; margin-top:.5rem; }
.filter-row :deep(.dms-select) { min-width:0; }
@container(max-width:48rem) {
  .filter-row { grid-template-columns:6rem 1fr auto; padding-block:.5rem; border-top:1px solid var(--line); }
  .filter-row > :nth-child(3), .filter-row input { grid-column:1/-1; }
  .filter-row > button { grid-column:3; grid-row:1; }
}
</style>
