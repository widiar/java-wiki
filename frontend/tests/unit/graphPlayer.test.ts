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

it('navigates the reader camera without editing nodes or triggering playback after a drag', async () => {
  const graph = newGraph()
  connect(graph, graph.nodes[0].id, addNode(graph, 'output'))
  const saved = JSON.stringify(graph)
  const ctx = { scale: vi.fn(), measureText: () => ({ width: 20 }) }
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(ctx as unknown as CanvasRenderingContext2D)
  const view = mount(GraphPlayer, { props: { graph } })
  try {
    const engine = view.vm.flow()!
    const canvas = view.get('canvas')
    engine.canvas.setPointerCapture = vi.fn()
    const initialScale = engine.camera.targetScale
    await view.get('[aria-label="Zoom in"]').trigger('click')
    expect(engine.camera.targetScale).toBeGreaterThan(initialScale)
    await canvas.trigger('wheel', { deltaY: 100 })
    expect(engine.camera.targetScale).toBeGreaterThan(initialScale)
    await canvas.trigger('wheel', { deltaY: 100, ctrlKey: true })
    expect(engine.camera.targetScale).toBeCloseTo(initialScale)
    const start = engine.camera.x
    const pointer = { pointerId: 1, isPrimary: true, button: 0, clientY: 20 }
    await canvas.trigger('pointerdown', { ...pointer, clientX: 20 })
    await canvas.trigger('pointermove', { ...pointer, clientX: 80 })
    await canvas.trigger('pointerup', { ...pointer, clientX: 80 })
    expect(engine.camera.x).toBeLessThan(start)
    const hit = vi.spyOn(engine, '_findNodeAt')
    await canvas.trigger('click')
    expect(hit).not.toHaveBeenCalled()
    await view.get('[aria-label="Fit to screen"]').trigger('click')
    expect(engine.camera.targetScale).toBeCloseTo(initialScale)
    await view.get('[aria-label="Fullscreen"]').trigger('click')
    expect(view.find('[aria-label="Exit fullscreen"]').exists()).toBe(true)
    await view.get('[aria-label="Exit fullscreen"]').trigger('click')
    expect(JSON.stringify(graph)).toBe(saved)
  } finally {
    view.unmount()
    vi.restoreAllMocks()
  }
})

it('restarts a running preview on the new condition without changing the saved graph', async () => {
  const graph = newGraph()
  const start = graph.nodes[0].id
  const decision = addNode(graph, 'conditional')
  graph.nodes[1].condition = true
  const first = connect(graph, start, decision)
  const yes = connect(graph, decision, addNode(graph, 'output'), 'right')
  const no = connect(graph, decision, addNode(graph, 'output'), 'bottom')
  const saved = JSON.stringify(graph)
  const ctx = { scale: vi.fn(), measureText: () => ({ width: 20 }) }
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(ctx as unknown as CanvasRenderingContext2D)
  const frames = vi.spyOn(window, 'requestAnimationFrame').mockReturnValue(1)
  const view = mount(GraphPlayer, { props: { graph } })
  try {
    const engine = view.vm.flow()!
    const node = engine.nodes.find(n => n.id === decision)!
    const hit = vi.spyOn(engine, '_findNodeAt').mockReturnValue(node)
    const tick = (elapsed: number) => {
      frames.mock.calls.at(-1)![0](performance.now() + elapsed)
      return (engine.packets[0] as { edge: { id: string } }).edge.id
    }
    const open = () => view.get('canvas').trigger('contextmenu', { button: 2 })
    await view.get('[aria-label=Play]').trigger('click')
    expect(tick(900)).toBe(yes)
    await open()
    expect(view.get('.reader-condition [aria-pressed=true]').text()).toContain('True')
    await view.findAll('.reader-condition button')[1].trigger('click')
    expect(view.find('[aria-label=Pause]').exists()).toBe(true)
    expect(tick(50)).toBe(first)
    expect(tick(900)).toBe(no)
    await view.get('[aria-label=Pause]').trigger('click')
    await open()
    await view.findAll('.reader-condition button')[2].trigger('click')
    expect(view.find('[aria-label=Play]').exists()).toBe(true)
    await open()
    expect(view.get('.reader-condition [aria-pressed=true]').text()).toBe('Use playback path')
    await view.get('.reader-condition button:last-child').trigger('click')
    await open()
    expect(view.get('.reader-condition [aria-pressed=true]').text()).toContain('True')
    await view.get('.reader-condition').trigger('keydown', { key: 'Escape' })
    hit.mockReturnValue(engine.nodes[0])
    await open()
    expect(view.find('.reader-condition').exists()).toBe(false)
    expect(JSON.stringify(graph)).toBe(saved)
  } finally {
    view.unmount()
    vi.restoreAllMocks()
  }
})
