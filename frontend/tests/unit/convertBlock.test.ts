import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import Page from '../../src/modules/wiki/Page.vue'
import ImportDialog from '../../src/modules/cinematic-flow/converter/ImportDialog.vue'
import { api } from '../../src/modules/wiki/api'
vi.mock('../../src/modules/wiki/api', () => ({ api: vi.fn(), message: String }))
const xml = '<mxGraphModel><root><mxCell id="a" vertex="1" value="Service"/></root></mxGraphModel>'
const content = JSON.stringify({ type: 'doc', content: [
  { type: 'diagram', attrs: { id: 'preview', xml } }, { type: 'paragraph' },
] })
const page = { id: 1, title: 'Guide', author: 'Team', modified: 'then', content }
async function edit() {
  const view = mount(Page, { props: { page }, global: { stubs: { GraphCanvas: true } } })
  await flushPromises()
  expect(view.find('[data-convert]').exists()).toBe(false)
  await view.get('[data-edit]').trigger('click')
  await view.get('.page-title').setValue('Local draft')
  await view.get('[data-convert]').trigger('click')
  await view.get('dialog .primary').trigger('click')
  await flushPromises()
  return view
}

it('previews a local block without changing the page or saving', async () => {
  const view = await edit()
  expect(view.text()).toContain('1 nodes')
  await view.get('.graph-editor').trigger('cancel')
  expect(view.get<HTMLInputElement>('.page-title').element.value).toBe('Local draft')
  expect(view.get('figure img').attributes('src')).toBe('/api/images/preview')
  expect(api).not.toHaveBeenCalled()
  view.unmount()
})

it('retains the source after invalid XML', () => {
  const view = mount(ImportDialog, { props: { xml: '<bad' } })
  expect(view.find('[role=alert]').exists()).toBe(true)
  expect(view.emitted('ready')).toBeUndefined()
  view.unmount()
})

it('retains a saved standalone graph when insertion is cancelled', async () => {
  vi.clearAllMocks()
  const view = await edit()
  vi.mocked(api).mockResolvedValueOnce({ id: 22 })
  await view.get('[aria-label="Graph name"]').setValue('Converted')
  await view.get('.graph-editor .flow-bar .primary').trigger('click')
  await flushPromises()
  expect(view.text()).toContain('Insert saved graph?')
  await view.get('dialog').trigger('cancel')
  expect(api).toHaveBeenCalledTimes(1)
  expect(view.find('figure img').exists()).toBe(true)
  expect(view.emitted('saved')).toBeUndefined()
  view.unmount()
})

it('inserts after the source and never overwrites XML or preview', async () => {
  vi.clearAllMocks()
  const view = await edit()
  vi.mocked(api).mockResolvedValueOnce({ id: 22 }).mockImplementation(async path => {
    if (path === 'pages/1') return page
    return { name: 'Converted', definition: { nodes: [], edges: [], groups: [] } }
  })
  await view.get('[aria-label="Graph name"]').setValue('Converted')
  await view.get('.graph-editor .flow-bar .primary').trigger('click')
  await flushPromises()
  await view.get('dialog .primary').trigger('click')
  await flushPromises()
  expect(api).not.toHaveBeenCalledWith('pages/1', 'PUT', expect.anything())
  await view.get('[data-save]').trigger('click')
  const form = vi.mocked(api).mock.calls.find(call => call[0] === 'pages/1')![2] as FormData
  const reader = new FileReader()
  const json = await new Promise<string>(resolve => {
    reader.onload = () => resolve(String(reader.result))
    reader.readAsText(form.get('page') as Blob)
  })
  expect(JSON.parse(json).content.content.slice(0, 2)).toEqual([
    { type: 'diagram', attrs: { id: 'preview', xml } }, { type: 'graph', attrs: { id: 22 } },
  ])
  view.unmount()
})

it('opens a shared embed in edit mode and refreshes the block after save', async () => {
  vi.resetAllMocks()
  const saved = { id: 22, name: 'Before', modified: 'then', definition: { nodes: [], edges: [], groups: [] } }
  vi.mocked(api).mockResolvedValueOnce(saved).mockResolvedValueOnce({ ...saved, name: 'After' })
  const content = JSON.stringify({ type: 'doc', content: [{ type: 'graph', attrs: { id: 22 } }] })
  const view = mount(Page, { props: { page: { ...page, content } }, global: { stubs: { GraphCanvas: true } } })
  await flushPromises()
  expect(view.find('.graph-title button').exists()).toBe(false)
  await view.get('[data-edit]').trigger('click')
  await view.get('.graph-title button').trigger('click')
  await view.get('[aria-label="Graph name"]').setValue('After')
  await view.get('.flow-bar .primary').trigger('click')
  await flushPromises()
  expect(api).toHaveBeenLastCalledWith('graphs/22', 'PUT', expect.objectContaining({ name: 'After' }))
  expect(view.get('.graph-title').text()).toContain('After')
  view.unmount()
})
