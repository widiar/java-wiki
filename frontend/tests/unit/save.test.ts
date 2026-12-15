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
