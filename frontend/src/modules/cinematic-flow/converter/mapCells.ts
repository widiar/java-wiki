import { labelBranch, portBranch } from '../decision'
import { uuid } from '../../../shared/uuid'
import type { Graph, Group, NodeType } from '../graphModel'
import { geometry, port, style } from './geometry'

export type Conversion = { graph: Graph; warnings: string[] }

/** Plain-text label of a cell (draw.io labels may hold HTML), max 240 chars. */
function label(cell: Element) {
  return (cell.getAttribute('value') ?? cell.parentElement?.getAttribute('label') ?? '')
    .replace(/<br\s*\/?>/gi, ' ').replace(/<[^>]+>/g, '').replace(/&nbsp;/g, ' ').replace(/&amp;/g, '&').trim().slice(0, 240)
}

/**
 * Converts a draw.io mxGraphModel into a cinematic-flow graph, with warnings for anything that
 * needs a manual check.
 *
 * Pass 1 indexes cells, finds containers (group/swimlane) and records which cells have
 * incoming/outgoing edges. Pass 2 maps vertices to nodes: rhombus = conditional,
 * cylinder = database, ellipse = input or output (by edge direction), the rest = process.
 * Labels attached to edges are collected instead. Pass 3 maps edges; an edge leaving a
 * decision gets its branch from its label (yes/no...) or, failing that, from its port.
 */
export function mapCells(model: Element): Conversion {
  const graph: Graph = { nodes: [], edges: [], groups: [] }
  const warnings: string[] = []
  const cells = new Map<string, Element>()
  const groups = new Map<string, Group>()
  const incoming = new Set<string>()
  const outgoing = new Set<string>()
  for (const cell of model.querySelectorAll('mxCell')) {
    const id = cell.getAttribute('id') || cell.parentElement?.getAttribute('id') || uuid()
    if (!id.trim() || id.length > 240 || cells.has(id)) throw new Error('Invalid or duplicate diagram ID.')
    cells.set(id, cell)
    const attrs = style(cell)
    if (attrs.has('group') || attrs.has('swimlane') || attrs.get('container') === '1') {
      groups.set(id, { id, name: label(cell) || 'Group', color: 'cyan', nodeIds: [] })
    }
    if (cell.getAttribute('edge') === '1') {
      const from = cell.getAttribute('source')
      const to = cell.getAttribute('target')
      if (from && to) { incoming.add(to); outgoing.add(from) }
    }
  }
  const edgeLabels = new Map<string, string[]>()
  for (const [id, cell] of cells) {
    const owner = cell.getAttribute('parent') ?? ''
    if (style(cell).has('edgeLabel') || (cells.get(owner)?.getAttribute('edge') === '1' && cell.getAttribute('vertex') === '1')) {
      if (!edgeLabels.has(owner)) edgeLabels.set(owner, [])
      edgeLabels.get(owner)!.push(label(cell))
      continue
    }
    if (cell.getAttribute('vertex') !== '1' || groups.has(id)) continue
    const parents: Element[] = []
    let parent = cell.getAttribute('parent')
    while (parent && cells.has(parent)) {
      const ancestor = cells.get(parent)!
      if (ancestor === cell || parents.includes(ancestor) || parents.length >= 64) throw new Error('Invalid group hierarchy.')
      if (ancestor.getAttribute('vertex') !== '1') break
      groups.get(parent)?.nodeIds.push(id)
      parents.push(ancestor)
      parent = ancestor.getAttribute('parent')
    }
    const attrs = style(cell)
    const shape = attrs.get('shape') || (cell.getAttribute('style') || '').split(';').find(token => token && !token.includes('=')) || 'rectangle'
    let type: NodeType = 'process'
    if (/^(rhombus|diamond)$/.test(shape)) type = 'conditional'
    else if (/^cylinder\d*$/.test(shape)) type = 'database'
    else if (shape === 'ellipse' && incoming.has(id) !== outgoing.has(id)) type = incoming.has(id) ? 'output' : 'input'
    else if (shape === 'ellipse') warnings.push('[' + id + '] Ellipse direction is ambiguous. Review node type.')
    else if (!['rectangle', 'rect', 'text'].includes(shape) || attrs.has('image')) {
      warnings.push('[' + id + '] Unsupported shape converted to a generic process.')
    }
    graph.nodes.push({ id, type, label: label(cell) || type, ...geometry(cell, parents), color: 'blue' })
  }
  if (!graph.nodes.length) throw new Error('No convertible shapes found.')
  for (const group of groups.values()) {
    if (!group.nodeIds.length) warnings.push('[' + group.id + '] Empty group skipped.')
  }
  graph.groups = Array.from(groups.values()).filter(group => group.nodeIds.length)
  const nodes = new Map(graph.nodes.map(n => [n.id, n]))
  for (const [id, cell] of cells) {
    if (cell.getAttribute('edge') !== '1') continue
    const from = cell.getAttribute('source') || ''
    const to = cell.getAttribute('target') || ''
    const start = nodes.get(from), end = nodes.get(to)
    if (!start || !end) { warnings.push('[' + id + '] Missing connection endpoint. Edge skipped.'); continue }
    const fromPort = port(cell, 'exit', start, end)
    const toPort = port(cell, 'entry', start, end)
    const labels = [label(cell), ...edgeLabels.get(id) ?? []].filter(Boolean)
    const rule = start.type === 'conditional' ? labels.map(labelBranch).find(Boolean) : undefined
    if (start.type === 'conditional' && !rule) {
      const inferred = portBranch(fromPort)
      warnings.push('[' + id + '] Review decision branch. ' + (inferred ? 'Using ' + inferred + ' from port.' : 'No rule inferred.'))
    }
    graph.edges.push({ id, from, to, label: labels.join(' ').slice(0, 240), color: 'blue', fromPort,
      toPort, order: graph.edges.length + 1, delay: 0, branch: rule ?? 'always' })
  }
  return { graph, warnings }
}
