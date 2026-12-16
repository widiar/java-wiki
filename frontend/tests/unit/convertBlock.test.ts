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
  await view.get('button').trigger('click')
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
