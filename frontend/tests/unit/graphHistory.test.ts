import { nextTick, ref } from 'vue'
import { expect, it } from 'vitest'
import { newGraph, addNode, connect, removeNode } from '../../src/modules/cinematic-flow/graphModel'
import { graphHistory, moveGroup } from '../../src/modules/cinematic-flow/graphHistory'

it('restores grouped nodes and their connections on undo', async () => {
  const graph = ref(newGraph())
  const a = graph.value.nodes[0].id
  const b = addNode(graph.value, 'input')
  connect(graph.value, a, b)
  const group = { id: 'g', name: 'Group', nodeIds: [a,b], color: 'cyan' as const }
  graph.value.groups.push(group)
  const history = graphHistory(graph)
  moveGroup(graph.value, group, 20, 50)
  await nextTick()
  removeNode(graph.value, b)
  await nextTick()
  history.undo()
  expect(graph.value.nodes[0].x).toBe(20)
  expect(graph.value.edges).toHaveLength(1)
  expect(graph.value.groups[0].nodeIds).toEqual([a,b])
  history.redo()
  expect(graph.value.nodes).toHaveLength(1)
})
