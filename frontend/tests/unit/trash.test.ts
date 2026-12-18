import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import Trash from '../../src/modules/wiki/Trash.vue'
import { api } from '../../src/modules/wiki/api'

vi.mock('../../src/modules/wiki/api', () => ({ api: vi.fn(), message: String }))

it('memulihkan halaman yang dipilih tanpa menghapus permanen', async () => {
  vi.mocked(api).mockResolvedValueOnce([{ id: 3, title: 'Uji', space: 'Tim' }]).mockResolvedValueOnce([])
  const view = mount(Trash)
  await flushPromises()
  expect(view.text()).toContain('restored as Private')
  const restore = view.get('[aria-label="Restore"]')
  expect(restore.text()).toBe('')
  expect(restore.find('svg').exists()).toBe(true)
  await restore.trigger('click')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('trash/3/restore', 'POST')
  expect(view.emitted('restored')).toEqual([[3]])
})

it('requires an exact title and allows cancellation before purge', async () => {
  vi.clearAllMocks()
  vi.mocked(api).mockResolvedValueOnce([{ id: 3, title: 'Test', space: 'Demo' }]).mockResolvedValueOnce([])
  const view = mount(Trash)
  await flushPromises()
  await view.get('[aria-label="Delete permanently"]').trigger('click')
  await view.get('dialog input').setValue('test')
  expect(view.get('button[type=submit]').attributes('disabled')).toBeDefined()
  await view.get('dialog input').setValue('Test')
  expect(view.get('button[type=submit]').attributes('disabled')).toBeUndefined()
  await view.get('dialog').trigger('cancel')
  expect(view.find('dialog').exists()).toBe(false)
  expect(api).toHaveBeenCalledTimes(2)
})

it('restores the entire space and reloads separately trashed pages', async () => {
  const space = { id: 5, name: 'Docs', slug: 'docs' }
  vi.mocked(api).mockResolvedValueOnce([]).mockResolvedValueOnce([space])
    .mockResolvedValueOnce(undefined).mockResolvedValueOnce([{ id: 2, title: 'Older', space: 'Docs' }]).mockResolvedValueOnce([])
  const view = mount(Trash)
  await flushPromises()
  expect(view.text()).toContain('Visitors can read Public pages again')
  await view.get('[aria-label="Restore space Docs"]').trigger('click')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('spaces/5/restore', 'POST')
  expect(view.emitted('spaceRestored')).toEqual([[space]])
  expect(view.text()).toContain('Older')
  view.unmount()
})

it('requires the exact space name and keeps unrelated pages with the same numeric id', async () => {
  vi.mocked(api).mockReset().mockResolvedValueOnce([{ id: 3, title: 'Other page', space: 'Other' }])
    .mockResolvedValueOnce([{ id: 3, name: 'Docs', slug: 'docs' }])
  const view = mount(Trash)
  await flushPromises()
  await view.get('[aria-label="Permanently delete space Docs"]').trigger('click')
  expect(view.get('dialog').text()).toContain('including pages already in Trash')
  const input = view.get('[aria-label="Confirm space name"]')
  await input.setValue('docs')
  await view.get('dialog form').trigger('submit')
  expect(api).toHaveBeenCalledTimes(2)
  await input.setValue('Docs')
  await view.get('dialog form').trigger('submit')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('spaces/trash/3', 'DELETE', { name: 'Docs' })
  expect(view.emitted('spacePurged')).toHaveLength(1)
  expect(view.text()).toContain('Other page')
  expect(view.text()).not.toContain('Docs')
  view.unmount()
})
