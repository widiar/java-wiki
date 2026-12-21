import { expect, it } from 'vitest'
import { addNode, connect, newGraph } from '../../src/modules/cinematic-flow/graphModel'
import { schedule } from '../../src/modules/cinematic-flow/simulation'

it('uses order, skips unreachable paths and never repeats a cycle', () => {
  const g = newGraph()
  const start = g.nodes[0].id
  const ok = addNode(g, 'output')
  const bad = addNode(g, 'output')
  const end = addNode(g, 'output')
  connect(g, start, ok)
  connect(g, start, bad)
  connect(g, bad, end)
  connect(g, end, bad)
  g.edges[0].branch = 'success'
  g.edges[1].branch = 'failure'
  g.edges[1].delay = 100
  expect(schedule(g, 'success').map(step => step.edge.to)).toEqual([ok])
  const fail = schedule(g, 'failure')
  expect(fail.map(step => step.edge.to)).toEqual([bad, end, bad])
  expect(fail[0].start).toBe(100)
  expect(fail[1].start).toBe(fail[0].end)
  g.edges[1].branch = 'success'
  expect(schedule(g, 'failure')).toHaveLength(0)
})

it('respects individual conditions, including false, and stops a click after one hop', () => {
  const graph = newGraph()
  const a = graph.nodes[0]
  a.type = 'conditional'
  const b = addNode(graph, 'conditional')
  const c = addNode(graph, 'output')
  connect(graph, a.id, b)
  connect(graph, b, c)
  graph.edges[0].branch = 'failure'
  graph.edges[1].branch = 'success'
  expect(schedule(graph, 'success')).toHaveLength(0)
  a.condition = false
  graph.nodes[1].condition = true
  expect(schedule(graph, 'failure')).toHaveLength(2)
  expect(schedule(graph, 'success', a.id).map(s => s.edge.to)).toEqual([b])
  expect(schedule(graph, 'failure', b).map(s => s.edge.to)).toEqual([c])
  expect(schedule(graph, 'failure', c)).toHaveLength(0)
})

it('routes manual and legacy decision connections by port or label, respecting explicit branches', () => {
  const graph = newGraph()
  const node = graph.nodes[0]
  node.type = 'conditional'
  node.condition = false
  const yes = addNode(graph, 'process')
  const no = addNode(graph, 'process')
  connect(graph, node.id, yes, 'right')
  connect(graph, node.id, no, 'bottom')
  const clicked = () => schedule(graph, 'success', node.id).map(s => s.edge.to)
  expect(clicked()).toEqual([no])
  graph.edges[0].branch = graph.edges[1].branch = 'always'
  expect(clicked()).toEqual([no])
  graph.edges[1].fromPort = 'right'
  graph.edges[0].label = 'True'
  graph.edges[1].label = '(n)'
  expect(clicked()).toEqual([no])
  graph.edges[1].branch = 'success'
  expect(clicked()).toEqual([])
  graph.edges[0].branch = 'both'
  expect(clicked()).toEqual([yes])
})

it('waits for arrival after deleting and redrawing an upstream connection', () => {
  const graph = newGraph()
  const a = graph.nodes[0].id
  const b = addNode(graph, 'process')
  const c = addNode(graph, 'output')
  const removed = connect(graph, a, b)
  connect(graph, b, c)
  graph.edges = graph.edges.filter(edge => edge.id !== removed)
  connect(graph, a, b)
  const saved = JSON.stringify(graph)
  expect(schedule(graph, 'success').map(step => step.edge.to)).toEqual([b, c])
  expect(JSON.stringify(graph)).toBe(saved)
})

it('uses order among available connections and preserves one-hop playback', () => {
  const graph = newGraph()
  const a = graph.nodes[0].id
  const b = addNode(graph, 'process')
  const c = addNode(graph, 'output')
  const d = addNode(graph, 'output')
  connect(graph, b, c)
  connect(graph, a, d)
  connect(graph, a, b)
  graph.edges[2].order = 1
  expect(schedule(graph, 'success').map(step => step.edge.to)).toEqual([b, c, d])
  expect(schedule(graph, 'success', a).map(step => step.edge.to)).toEqual([b, d])
})
