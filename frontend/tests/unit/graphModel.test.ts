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

import { connect } from '../../src/modules/cinematic-flow/graphModel'
it('connects existing nodes and removes edges with their endpoints', () => {
  const graph = newGraph()
  const from = graph.nodes[0].id
  const to = addNode(graph, 'output')
  connect(graph, from, to)
  connect(graph, from, 'missing')
  expect(graph.edges).toHaveLength(1)
  removeNode(graph, to)
  expect(graph.edges).toHaveLength(0)
})

it('round trips presentation settings outside engine state', () => {
  const graph = newGraph()
  connect(graph, graph.nodes[0].id, addNode(graph, 'output'))
  Object.assign(graph.edges[0], { order: 3, delay: 240, color: 'red' })
  expect(JSON.parse(JSON.stringify(graph)).edges[0]).toMatchObject({ order: 3, delay: 240, color: 'red' })
})
