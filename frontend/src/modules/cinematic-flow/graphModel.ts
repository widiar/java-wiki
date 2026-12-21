import { uuid } from '../../shared/uuid'
export const nodeTypes = ['process','conditional','input','output','database','thread'] as const
export const colors = ['blue','green','amber','red','purple','cyan'] as const
export const ports = ['left','right','top','bottom'] as const
export type Color = typeof colors[number]
export type NodeType = typeof nodeTypes[number]
export type Port = typeof ports[number]
export type GraphNode = { id: string; type: NodeType; condition?: boolean; label: string; sublabel?: string; x: number; y: number; width: number; height: number; color: Color }
export type Edge = { id: string; from: string; to: string; label: string; sublabel?: string; color: Color; fromPort: Port; toPort: Port; order?: number; delay?: number; branch?: 'always' | 'both' | 'success' | 'failure' }
export type Group = { id: string; name: string; color: Color; nodeIds: string[] }
export type Graph = { nodes: GraphNode[]; edges: Edge[]; groups: Group[] }
export type SavedGraph = { id: number; name: string; definition: Graph; modified: string }
export function newGraph(): Graph {
  return { nodes: [{ id: uuid(), type: 'process', label: 'Process', x: 0, y: 0, width: 180, height: 86, color: 'blue' }],
    edges: [], groups: [] }
}

export function addNode(graph: Graph, type: NodeType, point = { x: graph.nodes.length * 230, y: 0 }) {
  const node: GraphNode = { id: uuid(), type, label: type[0].toUpperCase() + type.slice(1),
    color: type === 'conditional' ? 'amber' : 'blue', ...point, width: 168, height: type === 'conditional' ? 140 : 86 }
  graph.nodes.push(node)
  return node.id
}

export function removeNode(graph: Graph, id: string) {
  graph.nodes = graph.nodes.filter(n => n.id !== id)
  graph.edges = graph.edges.filter(edge => edge.from !== id && edge.to !== id)
  graph.groups.forEach(group => { group.nodeIds = group.nodeIds.filter(member => member !== id) })
  graph.groups = graph.groups.filter(group => group.nodeIds.length)
}

export function connect(graph: Graph, from: string, to: string, fromPort: Port = 'right', toPort: Port = 'left') {
  if (![from, to].every(id => graph.nodes.some(n => n.id === id))) return
  if (!ports.includes(fromPort) || !ports.includes(toPort)) return
  const id = uuid()
  graph.edges.push({ id, from, to, label: '', color: 'blue', fromPort, toPort, order: graph.edges.length + 1, delay: 0, branch: 'always' })
  return id
}

export function copySelection(graph: Graph, ids: string[]) {
  const selected = new Set(ids)
  return {
    nodes: graph.nodes.filter(n => selected.has(n.id)).map(n => ({ ...n })),
    edges: graph.edges.filter(e => selected.has(e.from) && selected.has(e.to)).map(e => ({ ...e })),
  }
}

export function pasteSelection(graph: Graph, copy: ReturnType<typeof copySelection>, offset: number) {
  const ids = new Map(copy.nodes.map(node => [node.id, uuid()]))
  for (const node of copy.nodes) {
    graph.nodes.push({ ...node, id: ids.get(node.id)!, x: node.x + offset, y: node.y + offset })
  }
  for (const edge of copy.edges) {
    graph.edges.push({ ...edge, id: uuid(), from: ids.get(edge.from)!, to: ids.get(edge.to)! })
  }
  return [...ids.values()]
}
