import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import GraphLibrary from '../../src/modules/cinematic-flow/GraphLibrary.vue'
import { newGraph } from '../../src/modules/cinematic-flow/graphModel'
import { api } from '../../src/modules/wiki/api'
vi.mock('../../src/modules/wiki/api', () => ({ api: vi.fn(), message: String, RequestError: Error }))
it('loads a graph by ID and retains local edits on conflict', async () => {
  const saved = { id: 1, name: 'Original', modified: 'now', definition: newGraph() }
  vi.mocked(api).mockResolvedValueOnce([saved]).mockResolvedValueOnce(saved).mockRejectedValueOnce(new Error('Conflict'))
  const view = mount(GraphLibrary, { global: { stubs: { GraphCanvas: true } } })
  await flushPromises()
  await view.get('[data-graph]').trigger('click')
  await flushPromises()
  await view.get('[aria-label="Graph name"]').setValue('Edited')
  await view.get('.graph-editor .primary').trigger('click')
  await flushPromises()
  expect(api).toHaveBeenLastCalledWith('graphs/1', 'PUT', expect.objectContaining({ modified: 'now', name: 'Edited' }))
  expect(view.text()).toContain('Conflict')
  expect(view.get<HTMLInputElement>('[aria-label="Graph name"]').element.value).toBe('Edited')
  expect(saved.name).toBe('Original')
  view.unmount()
})

it('creates from the page picker and inserts the saved graph ID', async () => {
  vi.mocked(api).mockResolvedValueOnce([]).mockResolvedValueOnce({ id: 25 })
  const view = mount(GraphLibrary, { props: { picking: true }, global: { stubs: { GraphCanvas: true } } })
  await flushPromises()
  expect(view.text()).toContain('Import draw.io')
  await view.get('.primary').trigger('click')
  await view.get('[aria-label="Graph name"]').setValue('Inline')
  await view.get('.flow-bar .primary').trigger('click')
  await flushPromises()
  expect(view.emitted('pick')).toEqual([[25]])
  view.unmount()
})
