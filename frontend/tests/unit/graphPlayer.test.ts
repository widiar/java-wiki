import { expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { addNode, connect, newGraph } from '../../src/modules/cinematic-flow/graphModel'
import GraphPlayer from '../../src/modules/cinematic-flow/GraphPlayer.vue'

it('keeps playback local, with pause and reset independent of the definition', async () => {
  const graph = newGraph()
  connect(graph, graph.nodes[0].id, addNode(graph, 'output'))
  const json = JSON.stringify(graph)
  const player = () => mount(GraphPlayer, { props: { graph }, global: { stubs: { GraphCanvas: true } } })
  const first = player()
  const other = player()
  await first.get('[aria-label=Play]').trigger('click')
  expect(first.find('[aria-label=Pause]').exists()).toBe(true)
  expect(other.find('[aria-label=Play]').exists()).toBe(true)
  await first.get('[aria-label=Pause]').trigger('click')
  await first.get('[aria-label=Reset]').trigger('click')
  expect(first.find('[aria-label=Play]').exists()).toBe(true)
  expect(JSON.stringify(graph)).toBe(json)
  first.unmount()
  other.unmount()
})

it('starts a packet from a clicked reader node without enabling editing', async () => {
  const graph = newGraph()
  connect(graph, graph.nodes[0].id, addNode(graph, 'output'))
  const ctx = { scale: vi.fn(), measureText: () => ({ width: 20 }) }
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(ctx as unknown as CanvasRenderingContext2D)
  const view = mount(GraphPlayer, { props: { graph } })
  try {
    const engine = view.vm.flow() as unknown as { _worldToScreen(x: number, y: number): { x: number; y: number } }
    const point = engine._worldToScreen(80, 40)
    await view.get('canvas').trigger('click', { clientX: point.x, clientY: point.y })
    expect(view.find('[aria-label=Pause]').exists()).toBe(true)
    expect(view.find('canvas[tabindex]').exists()).toBe(false)
  } finally {
    view.unmount()
    vi.restoreAllMocks()
  }
})

it('opens the playback path menu above the bottom controls and selects Failure', async () => {
  const view = mount(GraphPlayer, { props: { graph: newGraph() }, global: { stubs: { GraphCanvas: true } } })
  await view.get('[aria-label="Playback path"]').trigger('click')
  const list = view.get('.playback-path [role=listbox]')
  expect(list.findAll('[role=option]').map(option => option.text())).toEqual(['Success', 'Failure'])
  await list.findAll('[role=option]')[1].trigger('click')
  expect(view.get('[role=combobox]').text()).toBe('Failure')
  view.unmount()
})
