<script setup lang="ts">
import { uuid } from '../../shared/uuid'
import Select from '../../shared/Select.vue'
import { computed, ref } from 'vue'
import { moveGroup } from './graphHistory'
import { connect, ports, colors, nodeTypes, removeNode, type Graph } from './graphModel'
const graph = defineModel<Graph>({ required: true })
const selected = defineModel<string>('selected')
const directions = [[-20,0,'←'],[20,0,'→'],[0,-20,'↑'],[0,20,'↓']] as const
const groupId = ref('')
const group = computed(() => graph.value.groups.find(g => g.id === groupId.value))
function addGroup() {
  if (!node.value) return
  groupId.value = uuid()
  graph.value.groups.push({ id: groupId.value, name: 'Group', color: 'cyan', nodeIds: [node.value.id] })
}
const edgeId = defineModel<string>('edgeId')
const decision = computed(() => graph.value.nodes.some(n => n.id === edge.value?.from && n.type === 'conditional'))
const edge = computed(() => graph.value.edges.find(e => e.id === edgeId.value))
function addEdge() {
  const from = selected.value
  const to = graph.value.nodes.find(n => n.id !== from)?.id
  if (!from || !to) return
  const useBottom = node.value?.type === 'conditional' &&
    graph.value.edges.some(e => e.from === from && e.fromPort === 'right') &&
    !graph.value.edges.some(e => e.from === from && e.fromPort === 'bottom')
  edgeId.value = useBottom ? connect(graph.value, from, to, 'bottom', 'top') : connect(graph.value, from, to)
}
const node = computed(() => graph.value.nodes.find(n => n.id === selected.value))
</script>
<template>
  <section class="properties">
    <h3>Properties</h3>
    <label>Node<Select v-model="selected" :options="graph.nodes.map(n => ({ value: n.id, label: n.label }))" /></label>
    <template v-if="node">
      <label>Label<input v-model="node.label" maxlength="240" /></label>
      <label>Sublabel<input v-model="node.sublabel" maxlength="240" /></label>
      <label>Type<Select :model-value="node.type" @update:model-value="if ($event && node.type !== $event) { node.type = $event; delete node.condition }" :options="nodeTypes.map(v => ({ value: v, label: v }))" /></label>
      <label v-if="node.type === 'conditional'">Condition
        <Select label="Condition" v-model="node.condition" :options="[{ value: undefined, label: 'Use preview path' }, { value: true, label: 'True · Success' }, { value: false, label: 'False · Failure' }]" />
      </label>
      <label>Color<Select v-model="node.color" :options="colors.map(v => ({ value: v, label: v }))" /></label>
      <div class="dimensions">
        <label v-for="key in (['x','y','width','height'] as const)" :key="key">{{ key }}
          <input v-model.number="node[key]" type="number" :min="key === 'width' || key === 'height' ? 1 : undefined" />
        </label>
      </div>
      <button @click="removeNode(graph, node.id); selected = graph.nodes[0]?.id">Remove node</button>
    </template>
    <h3>Connections</h3>
    <button :disabled="!node || graph.nodes.length < 2" @click="addEdge">Add connection</button>
    <label>Connection<Select v-model="edgeId" :options="[{ value: undefined, label: 'Choose a connection' }, ...graph.edges.map((e, i) => ({ value: e.id, label: `${i + 1}. ${e.label || 'Connection'}` }))]" /></label>
    <template v-if="edge">
      <label>Connection label<input v-model="edge.label" maxlength="240" /></label>
      <label>Connection sublabel<input v-model="edge.sublabel" maxlength="240" /></label>
      <label v-for="key in (['from','to'] as const)" :key="key">{{ key }}
        <Select v-model="edge[key]" :options="graph.nodes.map(n => ({ value: n.id, label: n.label }))" />
      </label>
      <label v-for="key in (['fromPort','toPort'] as const)" :key="key">{{ key }}
        <Select v-model="edge[key]" :options="ports.map(v => ({ value: v, label: v }))" />
      </label>
      <label>Branch<Select v-model="edge.branch" :options="[{ value: 'always', label: decision ? 'Auto (label or port)' : 'Default' }, { value: 'success', label: 'True · Success' }, { value: 'failure', label: 'False · Failure' }, { value: 'both', label: 'Always' }]" /></label>
      <small v-if="decision && (!edge.branch || edge.branch === 'always')">Auto uses a Yes/No label first, then right for True or bottom for False.</small>
      <label>Order<input type="number" min="0" step="1" v-model.number="edge.order" /></label>
      <label>Delay (ms)<input type="number" min="0" step="1" v-model.number="edge.delay" /></label>
      <label>Line color<Select v-model="edge.color" :options="colors.map(v => ({ value: v, label: v }))" /></label>
      <button @click="graph.edges = graph.edges.filter(e => e.id !== edgeId); edgeId = undefined">Remove connection</button>
    </template>
    <h3>Groups</h3>
    <button @click="addGroup" :disabled="!node">Group selected node</button>
    <label>Group<Select v-model="groupId" :options="[{ value: '', label: 'Choose a group' }, ...graph.groups.map(g => ({ value: g.id, label: g.name }))]" /></label>
    <template v-if="group">
      <label>Group name<input v-model="group.name" maxlength="240" /></label>
      <label>Group color<Select v-model="group.color" :options="colors.map(v => ({ value: v, label: v }))" /></label>
      <label v-for="n in graph.nodes" :key="n.id" class="member">
        <input v-model="group.nodeIds" type="checkbox" :value="n.id"
          :disabled="group.nodeIds.length === 1 && group.nodeIds[0] === n.id" />{{ n.label }}
      </label>
      <div class="tools">
        <button v-for="[x,y,label] in directions" :key="label" :title="'Move group ' + label"
          @click="moveGroup(graph, group, x, y)">{{ label }}</button>
      </div>
      <button @click="graph.groups = graph.groups.filter(g => g.id !== groupId)">Ungroup</button>
    </template>
  </section>
</template>
<style>
.workspace .properties label.member { display: flex; gap: .4rem; align-items: center; }
.workspace .properties .member input { width: auto; }
.properties, .palette { overflow: auto; min-height: 0; font-size: .875rem; padding: .5rem; }
.properties h3, .palette h3 { color: var(--muted); margin: .5rem 0 1rem; }
.dimensions { display: grid; grid-template-columns: 1fr 1fr; gap: .5rem; }
.graph-editor .palette button { width: 100%; margin-bottom: .4rem; border: 1px solid var(--line); text-transform: capitalize; }
</style>
