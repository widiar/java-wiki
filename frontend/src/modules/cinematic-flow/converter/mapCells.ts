import type { Graph } from '../graphModel'
export type Conversion = { graph: Graph; warnings: string[] }
export function mapCells(model: Element): Conversion {
  const graph: Graph = { nodes: [], edges: [], groups: [] }
  const warnings: string[] = []
  const cells = Array.from(model.querySelectorAll('mxCell'))
  for (const cell of cells.filter(c => c.getAttribute('vertex') === '1')) {
    const id = cell.getAttribute('id') || crypto.randomUUID()
    graph.nodes.push({ id, type: 'process', label: cell.getAttribute('value') || 'Process',
      x: graph.nodes.length * 200, y: 0, width: 168, height: 86, color: 'blue' })
  }
  if (!graph.nodes.length) throw new Error('No convertible shapes found.')
  const ids = new Set(graph.nodes.map(n => n.id))
  for (const edge of cells.filter(c => c.getAttribute('edge') === '1')) {
    const from = edge.getAttribute('source') || ''
    const to = edge.getAttribute('target') || ''
    if (!ids.has(from) || !ids.has(to)) { warnings.push('Disconnected edge'); continue }
    graph.edges.push({ id: crypto.randomUUID(), from, to, label: edge.getAttribute('value') || '',
      color: 'blue', fromPort: 'right', toPort: 'left' })
  }
  return { graph, warnings }
}
