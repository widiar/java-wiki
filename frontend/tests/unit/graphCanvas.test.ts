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
