export const nodeTypes = ['process','conditional','input','output','database','thread'] as const
export const colors = ['blue','green','amber','red','purple','cyan'] as const
export const ports = ['left','right','top','bottom'] as const
export type Color = typeof colors[number]
export type NodeType = typeof nodeTypes[number]
export type Port = typeof ports[number]
export type GraphNode = { id: string; type: NodeType; label: string; x: number; y: number; width: number; height: number; color: Color }
export type Edge = { id: string; from: string; to: string; label: string; color: Color; fromPort: Port; toPort: Port }
export type Group = { id: string; name: string; color: Color; nodeIds: string[] }
export type Graph = { nodes: GraphNode[]; edges: Edge[]; groups: Group[] }
export type SavedGraph = { id: number; name: string; definition: Graph; modified: string }
export function newGraph(): Graph {
  return { nodes: [{ id: crypto.randomUUID(), type: 'process', label: 'Process', x: 0, y: 0, width: 180, height: 86, color: 'blue' }],
    edges: [], groups: [] }
}
