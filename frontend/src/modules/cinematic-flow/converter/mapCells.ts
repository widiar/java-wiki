import type { Graph, Group, NodeType } from '../graphModel'
import { geometry, port, style } from './geometry'

export type Conversion = { graph: Graph; warnings: string[] }

function label(cell: Element) {
  return (cell.getAttribute('value') ?? cell.parentElement?.getAttribute('label') ?? '')
    .replace(/<br\s*\/?>/gi, ' ').replace(/<[^>]+>/g, '').replace(/&nbsp;/g, ' ').replace(/&amp;/g, '&').trim().slice(0, 240)
}

export function mapCells(model: Element): Conversion {
  const graph: Graph = { nodes: [], edges: [], groups: [] }
  const warnings: string[] = []
  const cells = new Map<string, Element>()
  const groups = new Map<string, Group>()
  const incoming = new Set<string>()
  const outgoing = new Set<string>()
  for (const cell of model.querySelectorAll('mxCell')) {
    const id = cell.getAttribute('id') || cell.parentElement?.getAttribute('id') || crypto.randomUUID()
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
  for (const [id, cell] of cells) {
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
  const ids = new Set(graph.nodes.map(n => n.id))
  const decisions = new Set(graph.nodes.filter(n => n.type === 'conditional').map(n => n.id))
  for (const [id, cell] of cells) {
    if (cell.getAttribute('edge') !== '1') continue
    const from = cell.getAttribute('source') || ''
    const to = cell.getAttribute('target') || ''
    if (!ids.has(from) || !ids.has(to)) { warnings.push('[' + id + '] Missing connection endpoint. Edge skipped.'); continue }
    if (decisions.has(from)) warnings.push('[' + id + '] Review decision branch. No success or failure rule inferred.')
    graph.edges.push({ id, from, to, label: label(cell), color: 'blue', fromPort: port(cell, 'exit'),
      toPort: port(cell, 'entry'), order: graph.edges.length + 1, delay: 0, branch: 'always' })
  }
  return { graph, warnings }
}
