import { decisionBranch } from './decision'
import type { Graph, Edge } from './graphModel'
export type Branch = 'success' | 'failure'
/**
 * Builds the packet animation timeline for one run of the graph.
 *
 * `branch` is the outcome to simulate (success or failure). A conditional node with a fixed
 * `condition` ignores it and always takes its own exit. Only edges that match the outcome are
 * kept, and only those reachable from the start nodes (no incoming edge, or type `input`).
 * With `source`, only that node's outgoing edges are scheduled.
 *
 * Ready edges play one after another in `order`: each waits its `delay` (ms), then runs for 800 ms.
 */
export function schedule(graph: Graph, branch: Branch, source?: string) {
  const conditions = new Map(graph.nodes.filter(n => n.type === 'conditional')
    .map(n => [n.id, n.condition === undefined ? branch : n.condition ? 'success' : 'failure']))
  function matches(edge: Edge) {
    const condition = conditions.get(edge.from)
    if (condition) {
      const route = decisionBranch(edge)
      return !route || route === condition
    }
    return !edge.branch || edge.branch === 'always' || edge.branch === 'both' || edge.branch === branch
  }
  const incoming = new Set(graph.edges.map(e => e.to))
  const reached = new Set(source === undefined
    ? graph.nodes.filter(n => !incoming.has(n.id) || n.type === 'input').map(n => n.id)
    : [source])
  const pending = graph.edges.filter(matches).sort((a, b) => (a.order ?? 0) - (b.order ?? 0))
  if (!reached.size && graph.edges.length) {
    const first = graph.edges.reduce((a, b) => (a.order ?? 0) <= (b.order ?? 0) ? a : b)
    reached.add(first.from)
  }

  // An upstream edge may have been redrawn last. Only prioritize edges ready to depart.
  const steps = []
  let time = 0
  while (pending.length) {
    const index = pending.findIndex(edge => reached.has(edge.from))
    if (index < 0) break
    const [edge] = pending.splice(index, 1)
    const start = time + (edge.delay ?? 0)
    time = start + 800
    steps.push({ edge, start, end: time })
    if (source === undefined) reached.add(edge.to)
  }
  return steps
}
