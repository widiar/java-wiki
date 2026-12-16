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

it('selects a curve and drags either end without creating another edge', () => {
  const ctx = { scale: vi.fn(), measureText: () => ({ width: 20 }) }
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(ctx as unknown as CanvasRenderingContext2D)
  const onEdge = vi.fn(), onReconnect = vi.fn(), onConnect = vi.fn()
  const nodes = ['a','b','c'].map((id, i) => ({ id, label: id, x: i * 400, y: 0, width: 180, height: 80, type: 'process' as const, color: 'blue' as const }))
  const { flow, destroy } = mountFlow(document.createElement('div'), { nodes, groups: [], edges: [
    { id: 'e', from: 'a', to: 'b', fromPort: 'right', toPort: 'left', color: 'blue', label: '' },
  ] }, { onEdge, onReconnect, onConnect, onMove: vi.fn(), onNodeClick: vi.fn() })
  const at = (x: number) => {
    const p = (flow as unknown as { _worldToScreen(x: number, y: number): { x: number; y: number } })._worldToScreen(x, 40)
    return { clientX: p.x, clientY: p.y }
  }
  function drag(start: number, end: number) {
    flow.canvas.dispatchEvent(new MouseEvent('mousedown', at(start)))
    window.dispatchEvent(new MouseEvent('mouseup', at(end)))
  }
  drag(290, 290)
  expect(onEdge).toHaveBeenCalledWith('e')
  flow.selectedEdge = 'e'
  drag(180, 810)
  drag(400, 810)
  drag(400, 650)
  expect(onReconnect.mock.calls.map(([change]) => change.end)).toEqual(['from', 'to'])
  expect(onReconnect).toHaveBeenCalledWith({ id: 'e', end: 'to', node: 'c', port: 'left' })
  expect(onConnect).not.toHaveBeenCalled()
  destroy()
  vi.restoreAllMocks()
})

it('resizes the selected node at zoom and double-clicks nodes and connections', () => {
  const ctx = { scale: vi.fn(), measureText: () => ({ width: 20 }) }
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(ctx as unknown as CanvasRenderingContext2D)
  const onResize = vi.fn(), onEdit = vi.fn(), onConnect = vi.fn(), onNodeClick = vi.fn()
  const nodes = ['a','b'].map((id,i) => ({ id, label: id, x: i*400, y: 0, width: 180, height: 80, type: 'process' as const, color: 'blue' as const }))
  const { flow, destroy } = mountFlow(document.createElement('div'), { nodes, groups: [], edges: [
    { id: 'e', from: 'a', to: 'b', fromPort: 'right', toPort: 'left', color: 'blue', label: '' },
  ] }, { onEdit, onResize, onConnect, onMove: vi.fn(), onNodeClick })
  try {
    flow.selectedNode = 'a'
    flow.camera.scale = 2
    const at = (x: number, y: number, dx = 0, dy = 0) => {
      const p = (flow as unknown as { _worldToScreen(x: number, y: number): { x: number; y: number } })._worldToScreen(x, y)
      return { clientX: p.x + dx, clientY: p.y + dy }
    }
    const canvas = flow.canvas
    canvas.dispatchEvent(new MouseEvent('dblclick', at(90, 40)))
    canvas.dispatchEvent(new MouseEvent('dblclick', at(290, 40)))
    expect(onEdit.mock.calls).toEqual([['a'], ['e']])
    canvas.dispatchEvent(new MouseEvent('mousedown', at(0, 0, -15, -15)))
    canvas.dispatchEvent(new MouseEvent('mousemove', at(0, 0, -55, -75)))
    expect(onResize).not.toHaveBeenCalled()
    window.dispatchEvent(new MouseEvent('mouseup', at(0, 0, -55, -75)))
    expect(onResize).toHaveBeenCalledWith(expect.objectContaining({ x: -20, y: -30, width: 200, height: 110 }))
    canvas.dispatchEvent(new MouseEvent('mousedown', at(180,25,15)))
    window.dispatchEvent(new MouseEvent('mouseup', at(200,25,15)))
    expect(flow.nodes[0]).toMatchObject({ width: 220, height: 110 })
    expect(onNodeClick).not.toHaveBeenCalled()
    expect(onConnect).not.toHaveBeenCalled()
  } finally { destroy(); vi.restoreAllMocks() }
})
