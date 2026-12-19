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
 * Edges play one after another in `order`: each waits its `delay` (ms), then runs for 800 ms.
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
  const queue = graph.nodes.filter(n => !incoming.has(n.id) || n.type === 'input').map(n => n.id)
  const outgoing = new Map<string, Edge[]>()
  const edges = [...graph.edges].sort((a,b) => (a.order ?? 0) - (b.order ?? 0))
  if (!queue.length && edges.length) queue.push(edges[0].from)
  for (const e of edges) {
    if (!matches(e)) continue
    if (!outgoing.has(e.from)) outgoing.set(e.from, [])
    outgoing.get(e.from)!.push(e)
  }
  const reachable = new Set<string>()
  for (const id of queue) {
    if (reachable.has(id)) continue
    reachable.add(id)
    for (const edge of outgoing.get(id) ?? []) queue.push(edge.to)
  }
  let time = 0
  return edges.filter(e => matches(e) && (source === undefined ? reachable.has(e.from) : e.from === source))
    .map(edge => {
      const start = time + (edge.delay ?? 0)
      time = start + 800
      return { edge, start, end: time }
    })
}
