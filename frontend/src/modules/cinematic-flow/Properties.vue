<script setup lang="ts">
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
  groupId.value = crypto.randomUUID()
  graph.value.groups.push({ id: groupId.value, name: 'Group', color: 'cyan', nodeIds: [node.value.id] })
}
const edgeId = defineModel<string>('edgeId')
const edge = computed(() => graph.value.edges.find(e => e.id === edgeId.value))
function addEdge() {
  const from = selected.value
  const to = graph.value.nodes.find(n => n.id !== from)?.id
  if (from && to) edgeId.value = connect(graph.value, from, to)
}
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
    <h3>Connections</h3>
    <button :disabled="!node || graph.nodes.length < 2" @click="addEdge">Add connection</button>
    <label>Connection<select v-model="edgeId">
      <option :value="undefined">Choose a connection</option>
      <option v-for="(e,i) in graph.edges" :value="e.id" :key="e.id">{{ i + 1 }}. {{ e.label || 'Connection' }}</option>
    </select></label>
    <template v-if="edge">
      <label>Connection label<input v-model="edge.label" maxlength="240" /></label>
      <label v-for="key in (['from','to'] as const)" :key="key">{{ key }}
        <select v-model="edge[key]"><option v-for="n in graph.nodes" :key="n.id" :value="n.id">{{ n.label }}</option></select>
      </label>
      <label v-for="key in (['fromPort','toPort'] as const)" :key="key">{{ key }}
        <select v-model="edge[key]"><option v-for="port in ports" :key="port">{{ port }}</option></select>
      </label>
      <label>Branch<select v-model="edge.branch">
        <option value="always">Always</option><option value="success">Success</option><option value="failure">Failure</option>
      </select></label>
      <label>Order<input type="number" min="0" step="1" v-model.number="edge.order" /></label>
      <label>Delay (ms)<input type="number" min="0" step="1" v-model.number="edge.delay" /></label>
      <label>Line color<select v-model="edge.color"><option v-for="color in colors" :key="color">{{ color }}</option></select></label>
      <button @click="graph.edges = graph.edges.filter(e => e.id !== edgeId)">Remove connection</button>
    </template>
    <h3>Groups</h3>
    <button @click="addGroup" :disabled="!node">Group selected node</button>
    <label>Group<select v-model="groupId">
      <option value="">Choose a group</option>
      <option v-for="g in graph.groups" :key="g.id" :value="g.id">{{ g.name }}</option>
    </select></label>
    <template v-if="group">
      <label>Group name<input v-model="group.name" maxlength="240" /></label>
      <label>Group color<select v-model="group.color"><option v-for="c in colors" :key="c">{{ c }}</option></select></label>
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
