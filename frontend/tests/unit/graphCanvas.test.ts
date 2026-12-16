import { expect, it, vi } from 'vitest'
import { mountFlow } from '../../src/modules/cinematic-flow/engine'

it('mounts isolated engines and releases canvas, frame and event listeners', () => {
  const ctx = { scale: vi.fn(), measureText: () => ({ width: 100 }) }
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(ctx as unknown as CanvasRenderingContext2D)
  const cancel = vi.spyOn(window, 'cancelAnimationFrame')
  const host = document.createElement('div')
  const one = mountFlow(host, { nodes: [{ id: 'a', label: 'A', x: 0, y: 0, width: 180, height: 80, type: 'process', color: 'blue' }], edges: [], groups: [] })
  const two = mountFlow(host, { nodes: [], edges: [], groups: [] })
  expect(host.querySelectorAll('canvas')).toHaveLength(2)
  expect(host.querySelector('canvas')?.getAttribute('data-engine')).toBe('cinematic-flow')
  expect(one.flow.nodes[0].x).toBe(0)
  one.theme(true)
  expect(one.flow.options.backgroundColor).not.toBe(two.flow.options.backgroundColor)
  one.destroy()
  expect(host.querySelectorAll('canvas')).toHaveLength(1)
  expect(cancel).toHaveBeenCalledOnce()
  two.destroy()
  expect(host.childElementCount).toBe(0)
  vi.restoreAllMocks()
})

it('connects by dragging a port handle onto another node and snaps to its nearest port', () => {
  const ctx = new Proxy({ measureText: () => ({ width: 100 }) }, { get: (t, k) => (t as Record<string | symbol, unknown>)[k] ?? vi.fn() })
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(ctx as unknown as CanvasRenderingContext2D)
  const onConnect = vi.fn()
  const host = document.createElement('div')
  const node = (id: string, x: number) => ({ id, label: id, x, y: 0, width: 180, height: 80, type: 'process' as const, color: 'blue' as const })
  const { flow, destroy } = mountFlow(host, { nodes: [node('a', 0), node('b', 400)], edges: [], groups: [] },
    { onConnect, onMove: vi.fn(), onNodeClick: vi.fn() })
  const engine = flow as unknown as { _worldToScreen(x: number, y: number): { x: number; y: number } }
  const at = (x: number, y: number) => { const p = engine._worldToScreen(x, y); return { clientX: p.x, clientY: p.y, bubbles: true } }
  const canvas = flow.canvas
  canvas.dispatchEvent(new MouseEvent('mousemove', at(90, 40)))
  canvas.dispatchEvent(new MouseEvent('mousedown', at(90, 80)))
  canvas.dispatchEvent(new MouseEvent('mousemove', at(420, 70)))
  window.dispatchEvent(new MouseEvent('mouseup', at(420, 70)))
  expect(onConnect).toHaveBeenCalledWith(expect.objectContaining({ from: 'a', to: 'b', fromPort: 'bottom', toPort: 'left' }))
  expect(flow.nodes[0].x).toBe(0)
  destroy()
  vi.restoreAllMocks()
})
