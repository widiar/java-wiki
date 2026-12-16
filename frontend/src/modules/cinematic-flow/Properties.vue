<script setup lang="ts">
import { computed } from 'vue'
import { colors, nodeTypes, removeNode, type Graph } from './graphModel'
const graph = defineModel<Graph>({ required: true })
const selected = defineModel<string>('selected')
const node = computed(() => graph.value.nodes.find(n => n.id === selected.value))
</script>
<template>
  <section class="properties">
    <h3>Properties</h3>
    <label>Node<select v-model="selected">
      <option v-for="n in graph.nodes" :key="n.id" :value="n.id">{{ n.label }}</option>
    </select></label>
    <template v-if="node">
      <label>Label<input v-model="node.label" maxlength="240" /></label>
      <label>Type<select v-model="node.type"><option v-for="type in nodeTypes" :key="type">{{ type }}</option></select></label>
      <label>Color<select v-model="node.color"><option v-for="color in colors" :key="color">{{ color }}</option></select></label>
      <div class="dimensions">
        <label v-for="key in (['x','y','width','height'] as const)" :key="key">{{ key }}
          <input v-model.number="node[key]" type="number" :min="key === 'width' || key === 'height' ? 1 : undefined" />
        </label>
      </div>
      <button @click="removeNode(graph, node.id); selected = graph.nodes[0]?.id">Remove node</button>
    </template>
  </section>
</template>
<style>
.properties, .palette { overflow: auto; min-height: 0; font-size: .875rem; padding: .5rem; }
.properties h3, .palette h3 { color: var(--muted); margin: .5rem 0 1rem; }
.dimensions { display: grid; grid-template-columns: 1fr 1fr; gap: .5rem; }
.graph-editor .palette button { width: 100%; margin-bottom: .4rem; border: 1px solid var(--line); text-transform: capitalize; }
</style>
