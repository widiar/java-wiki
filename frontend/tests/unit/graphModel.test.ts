import { expect, it } from 'vitest'
import { addNode, removeNode, nodeTypes, newGraph } from '../../src/modules/cinematic-flow/graphModel'
it('places all six node types and preserves independent IDs and bounds', () => {
  const graph = newGraph()
  removeNode(graph, graph.nodes[0].id)
  for (const type of nodeTypes) addNode(graph, type, { x: -7, y: 10 })
  expect(graph.nodes.map(n => n.type)).toEqual(nodeTypes)
  expect(new Set(graph.nodes.map(n => n.id)).size).toBe(6)
  expect(graph.nodes[0].x).toBe(-7)
})
