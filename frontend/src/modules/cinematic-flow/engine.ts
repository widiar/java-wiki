import CinematicFlow from '../../../vendor/cinematic-flow.mjs'
import type { Graph, GraphNode, Port } from './graphModel'

export type Reconnect = { id: string; end: 'from' | 'to'; node: string; port: Port }
type Events = { onBoxSelect?(ids: string[]): void; onEdit?(id: string): void; onResize?(node: GraphNode): void; onEdge?(id?: string): void; onReconnect?(change: Reconnect): void; onMove(node: GraphNode): void; onNodeClick(node: GraphNode, event: MouseEvent): void; onConnect(edge: { from: string; to: string }): void }
/**
 * Mounts the vendored CinematicFlow canvas on `host` and loads `graph`.
 * Passing `events` makes the canvas editable; without it the canvas is read-only (player).
 * Returns the engine, a `theme(dark)` switch and `destroy()` for cleanup.
 */
export function mountFlow(host: HTMLElement, graph: Graph, events?: Events) {
  const flow = new CinematicFlow(host, { interactive: !!events, autoSpawnPackets: false,
    soundEnabled: false, zoomOnClick: false, ...events })
  flow.canvas.dataset.engine = "cinematic-flow"
  function theme(dark: boolean) {
    flow.options.backgroundColor = dark ? '#101b2e' : '#f1f6fc'
    flow.options.gridColor = dark ? '#293c57' : '#d1deef'
    flow._gridPattern = null
  }
  theme(!!host.closest('[data-theme=dark]'))
  flow.loadJSON(graph)
  const observer = typeof ResizeObserver === 'function' ? new ResizeObserver(() => flow._resizeCanvas()) : null
  observer?.observe(host)
  return { flow, theme, destroy() { observer?.disconnect(); flow.destroy() } }
}
