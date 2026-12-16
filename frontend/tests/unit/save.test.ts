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
  await view.get('button').trigger('click')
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
  await view.get('button').trigger('click')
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
  await view.get('button').trigger('click')
  const visibility = view.get<HTMLSelectElement>('select[aria-label=Visibility]')
  expect(visibility.element.value).toBe('PRIVATE')
  await visibility.setValue('PUBLIC')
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
