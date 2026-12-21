import GraphCanvas from '../../src/modules/cinematic-flow/GraphCanvas.vue'
import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import GraphEditor from '../../src/modules/cinematic-flow/GraphEditor.vue'
import { newGraph } from '../../src/modules/cinematic-flow/graphModel'
import { api, RequestError } from '../../src/modules/wiki/api'
vi.mock('../../src/modules/wiki/api', async importOriginal => ({
  ...await importOriginal<typeof import('../../src/modules/wiki/api')>(), api: vi.fn(),
}))
it('keeps a public draft on cancel and only resubmits after confirmation', async () => {
  const initial = { id: 4, name: 'A', modified: 'now', definition: newGraph() }
  vi.mocked(api).mockRejectedValueOnce(new RequestError(412)).mockRejectedValueOnce(new RequestError(412)).mockResolvedValueOnce(initial)
  const view = mount(GraphEditor, { props: { initial }, global: { stubs: { GraphCanvas: true } } })
  await view.get('[aria-label="Graph name"]').setValue('B')
  await view.get('.flow-bar .primary').trigger('click')
  await flushPromises()
  await view.get('dialog dialog').trigger('cancel')
  expect(api).toHaveBeenCalledTimes(1)
  expect(view.get<HTMLInputElement>('[aria-label="Graph name"]').element.value).toBe('B')
  await view.get('.flow-bar .primary').trigger('click')
  await flushPromises()
  await view.get('dialog dialog .primary').trigger('click')
  await flushPromises()
  expect(api).toHaveBeenLastCalledWith('graphs/4','PUT',expect.objectContaining({ confirmPublic: true, modified: 'now' }))
  expect(view.emitted('saved')).toHaveLength(1)
  view.unmount()
})

it('requires a fresh confirmation after a rejected attempt', async () => {
  vi.clearAllMocks()
  const initial = { id: 4, name: 'A', modified: 'now', definition: newGraph() }
  vi.mocked(api).mockRejectedValueOnce(new RequestError(412)).mockRejectedValueOnce(new RequestError(409))
  const view = mount(GraphEditor, { props: { initial }, global: { stubs: { GraphCanvas: true } } })
  await view.get('.flow-bar .primary').trigger('click')
  await flushPromises()
  await view.get('dialog dialog .primary').trigger('click')
  await flushPromises()
  expect(view.get('[role=alert]').text()).toContain('Copy your graph')
  expect(view.find('dialog dialog').exists()).toBe(false)
  view.unmount()
})

it('collapses properties, edits conditions and deletes only the selected item outside fields', async () => {
  const graph = newGraph()
  const first = graph.nodes[0]
  first.type = 'conditional'
  graph.nodes.push({ ...first, id: 'second', x: 300 })
  graph.edges.push({ id: 'edge', from: first.id, to: 'second', fromPort: 'right', toPort: 'left', label: 'route', color: 'blue' })
  const initial = { id: 4, name: 'Flow', modified: 'now', definition: graph }
  const view = mount(GraphEditor, { props: { initial }, global: { stubs: { GraphCanvas: true } } })
  const canvas = view.getComponent(GraphCanvas)
  const toggle = view.get('.flow-bar [aria-expanded]')
  await toggle.trigger('click')
  expect(view.get('.flow-layout').classes()).toContain('compact')
  expect(view.get('.properties').attributes('style')).toContain('display: none')
  await toggle.trigger('click')
  canvas.vm.$emit('condition', first.id, new MouseEvent('contextmenu'))
  await flushPromises()
  await view.findAll('.condition-menu button')[1].trigger('click')
  expect(view.get('[aria-label="Condition"]').text()).toContain('False')
  canvas.vm.$emit('edge', 'edge')
  await flushPromises()
  await view.get('[aria-label="Graph name"]').trigger('keydown', { key: 'Delete' })
  expect(canvas.props('graph').edges).toHaveLength(1)
  await view.get('.graph-editor').trigger('keydown', { key: 'Delete' })
  expect(canvas.props('graph').edges).toHaveLength(0)
  expect(canvas.props('graph').nodes).toHaveLength(2)
  canvas.vm.$emit('select', 'second')
  await view.get('.graph-editor').trigger('keydown', { key: 'Delete' })
  expect(canvas.props('graph').nodes).toEqual([{ ...first, condition: false }])
  view.unmount()
})

it('applies labels as a single undoable edit and discards cancelled text', async () => {
  const definition = newGraph()
  const node = definition.nodes[0]
  definition.nodes.push({ ...node, id: 'end', x: 300 })
  definition.edges.push({ id: 'edge', from: node.id, to: 'end', fromPort: 'right', toPort: 'left', label: '', color: 'blue' })
  const initial = { id: 4, name: 'Flow', modified: 'now', definition }
  const view = mount(GraphEditor, { props: { initial }, global: { stubs: { GraphCanvas: true } } })
  const canvas = view.getComponent(GraphCanvas)
  for (const id of [node.id, 'edge']) {
    canvas.vm.$emit('editLabel', id)
    await flushPromises()
    const inputs = view.findAll('dialog dialog input')
    await inputs[0].setValue('Title')
    await inputs[1].setValue('Subtitle')
    await view.get('dialog dialog form').trigger('submit')
  }
  const graph = () => canvas.props('graph')
  expect(graph().nodes[0]).toMatchObject({ label: 'Title', sublabel: 'Subtitle' })
  expect(graph().edges[0]).toMatchObject({ label: 'Title', sublabel: 'Subtitle' })
  await view.get('.flow-bar button').trigger('click')
  expect(graph().edges[0]).toEqual(definition.edges[0])
  canvas.vm.$emit('editLabel', node.id)
  await flushPromises()
  await view.get('dialog dialog input').setValue('Discard')
  await view.get('dialog dialog').trigger('cancel')
  expect(graph().nodes[0].label).toBe('Title')
  view.unmount()
})

it('moves and pastes selected nodes with only internal edges as undoable edits', async () => {
  const graph = newGraph()
  const a = graph.nodes[0]
  graph.nodes.push({ ...a, id: 'b', x: 250, type: 'conditional', condition: false }, { ...a, id: 'c', x: 500 })
  const edge = { id: 'e', from: a.id, to: 'b', fromPort: 'right', toPort: 'left', color: 'red', label: 'ok', delay: 160 } as const
  graph.edges.push(edge, { ...edge, id: 'external', from: 'b', to: 'c' })
  const initial = { id: 4, name: 'Flow', modified: 'now', definition: graph }
  const view = mount(GraphEditor, { props: { initial }, global: { stubs: { GraphCanvas: true } } })
  const canvas = view.getComponent(GraphCanvas)
  const dialog = view.get('.graph-editor')
  const undo = view.findAll('.flow-bar button').find(b => b.text() === 'Undo')!
  canvas.vm.$emit('select', 'b', true)
  await flushPromises()
  expect(canvas.props('nodeIds')).toEqual([a.id, 'b'])
  canvas.vm.$emit('move', { ...a, x: 20, y: -40 })
  await flushPromises()
  expect(canvas.props('graph').nodes.map(n => [n.x, n.y])).toEqual([[20,-40],[270,-40],[500,0]])
  await undo.trigger('click')
  expect(canvas.props('graph')).toEqual(graph)
  canvas.vm.$emit('boxSelect', [a.id, 'b'])
  await dialog.trigger('keydown', { key: 'c', ctrlKey: true })
  await view.get('[aria-label="Graph name"]').trigger('keydown', { key: 'v', ctrlKey: true })
  expect(canvas.props('graph').nodes).toHaveLength(3)
  await dialog.trigger('keydown', { key: 'v', metaKey: true })
  const pasted = canvas.props('graph')
  expect(pasted.nodes).toHaveLength(5)
  expect(pasted.nodes[4]).toMatchObject({ type: 'conditional', condition: false })
  expect(pasted.edges).toHaveLength(3)
  expect(pasted.edges[2]).toEqual({ ...edge, id: expect.any(String), from: pasted.nodes[3].id, to: pasted.nodes[4].id })
  expect(pasted.edges[2].id).not.toBe(edge.id)
  await undo.trigger('click')
  expect(canvas.props('graph')).toEqual(graph)
  canvas.vm.$emit('select', 'b', false)
  await dialog.trigger('keydown', { key: 'c', ctrlKey: true })
  await dialog.trigger('keydown', { key: 'v', ctrlKey: true })
  expect(canvas.props('graph').nodes).toHaveLength(4)
  expect(canvas.props('graph').edges).toHaveLength(2)
  view.unmount()
})
