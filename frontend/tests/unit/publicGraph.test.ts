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
