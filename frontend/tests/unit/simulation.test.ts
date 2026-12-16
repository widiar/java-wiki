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
