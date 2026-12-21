import type { Graph, GraphNode } from '../src/modules/cinematic-flow/graphModel'
export default class CinematicFlow {
  constructor(host: HTMLElement, options: Record<string, unknown>)
  camera: Record<string, number>
  canvas: HTMLCanvasElement
  selectedNodes?: Set<string>
  selectedNode?: string
  selectedEdge?: string
  _findNodeAt(x: number, y: number): GraphNode | undefined
  nodes: GraphNode[]
  edges: { id: string }[]
  packets: unknown[]
  options: { backgroundColor: string; gridColor: string }
  _gridPattern: CanvasPattern | null
  _resizeCanvas(): void
  _worldToScreen(x: number, y: number): { x: number; y: number }
  _screenToWorld(x: number, y: number): { x: number; y: number }
  loadJSON(data: Graph): void
  fitView(smooth?: boolean): void
  zoomIn(): void
  zoomOut(): void
  destroy(): void
}
