import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import Page from '../../src/modules/wiki/Page.vue'
import { api } from '../../src/modules/wiki/api'

vi.mock('../../src/modules/wiki/api', () => ({ api: vi.fn(), message: String }))
const page = { id: 1, title: 'Halo', content: '{"type":"doc","content":[{"type":"paragraph"}]}', author: 'Tim', modified: '2026-01-01T00:00:00Z' }

it('hanya mengirim perubahan saat menekan Simpan', async () => {
  vi.mocked(api).mockResolvedValueOnce({ ...page, title: 'Baru' })
  const view = mount(Page, { props: { page } })
  await flushPromises()
  await view.get('[data-edit]').trigger('click')
  await view.get('input').setValue('Baru')
  expect(api).not.toHaveBeenCalled()
  await view.get('[data-save]').trigger('click')
  await flushPromises()
  expect(api).toHaveBeenCalledOnce()
  expect(view.emitted('saved')?.[0]).toEqual([{ ...page, title: 'Baru' }])
  view.unmount()
})

it('mencegah klik ganda dan mempertahankan draf ketika gagal', async () => {
  vi.clearAllMocks()
  let fail!: () => void
  vi.mocked(api).mockReturnValueOnce(new Promise((_, reject) => { fail = () => reject(new Error('gagal')) }))
  const view = mount(Page, { props: { page } })
  await flushPromises()
  await view.get('[data-edit]').trigger('click')
  await view.get('input').setValue('Draf')
  await view.get('[data-save]').trigger('click')
  await view.get('[data-save]').trigger('click')
  expect(api).toHaveBeenCalledOnce()
  fail()
  await flushPromises()
  expect(view.text()).toContain('Unsaved changes')
  expect(view.get<HTMLInputElement>('input').element.value).toBe('Draf')
  expect(view.emitted('saved')).toBeUndefined()
  view.unmount()
})

it('only sends visibility with explicit Save', async () => {
  vi.clearAllMocks()
  vi.mocked(api).mockResolvedValueOnce(page)
  const view = mount(Page, { props: { page } })
  await flushPromises()
  await view.get('[data-edit]').trigger('click')
  const visibility = view.get('[data-visibility]')
  expect(visibility.text()).toBe('Publish to public')
  await visibility.trigger('click')
  expect(view.find('[data-confirm-visibility]').exists()).toBe(false)
  expect(visibility.text()).toBe('Make private')
  expect(api).not.toHaveBeenCalled()
  await view.get('[data-save]').trigger('click')
  const body = vi.mocked(api).mock.calls[0]![2] as FormData
  const reader = new FileReader()
  const json = await new Promise<string>(resolve => {
    reader.onload = () => resolve(String(reader.result))
    reader.readAsText(body.get('page') as Blob)
  })
  expect(JSON.parse(json).visibility).toBe('PUBLIC')
  view.unmount()
})

it('publishes from read mode only after confirmation and keeps the content', async () => {
  vi.clearAllMocks()
  vi.mocked(api).mockResolvedValueOnce({ ...page, visibility: 'PUBLIC' })
  const view = mount(Page, { props: { page }, attachTo: document.body })
  await flushPromises()
  await view.get('[data-visibility]').trigger('click')
  expect(api).not.toHaveBeenCalled()
  await view.get('[data-confirm-visibility]').trigger('click')
  await flushPromises()
  const body = vi.mocked(api).mock.calls[0]![2] as FormData
  const json = JSON.parse(await (body.get('page') as Blob).text())
  expect(json).toMatchObject({ visibility: 'PUBLIC', title: 'Halo', content: JSON.parse(page.content) })
  expect(view.emitted('saved')?.[0]).toEqual([{ ...page, visibility: 'PUBLIC' }])
  view.unmount()
})

it('reverts a failed publish without leaving unsaved changes', async () => {
  vi.clearAllMocks()
  vi.mocked(api).mockRejectedValueOnce(new Error('Conflict'))
  const view = mount(Page, { props: { page }, attachTo: document.body })
  await flushPromises()
  await view.get('[data-visibility]').trigger('click')
  await view.get('[data-confirm-visibility]').trigger('click')
  await flushPromises()
  expect(view.get('[data-visibility]').text()).toBe('Publish to public')
  expect(view.emitted('dirty')?.at(-1)).toEqual([false])
  expect(view.get('[role=alert]').text()).toBe('Error: Conflict')
  view.unmount()
})

it('offers Move and Delete as floating actions outside edit mode', async () => {
  const view = mount(Page, { props: { page } })
  await flushPromises()
  const fab = view.get('[aria-label="Page actions"]')
  await fab.findAll('button').find(b => b.text() === 'Move')!.trigger('click')
  await fab.findAll('button').find(b => b.text() === 'Delete')!.trigger('click')
  expect(view.emitted('move')).toHaveLength(1)
  expect(view.emitted('delete')).toHaveLength(1)
  await view.get('[data-edit]').trigger('click')
  expect(view.get('[aria-label="Page actions"]').text()).toBe('Save')
  view.unmount()
})

it('shows the last editor display name and hides the label for pages without an editor', async () => {
  const view = mount(Page, { props: { page: { ...page, author: 'Rina Putri' } } })
  await flushPromises()
  expect(view.get('.page-actions small').text()).toBe('Last edited by Rina Putri')
  await view.setProps({ page: { ...page, author: '' } })
  expect(view.find('.page-actions small').exists()).toBe(false)
  view.unmount()
})
