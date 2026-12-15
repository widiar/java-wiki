import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import Trash from '../../src/modules/wiki/Trash.vue'
import { api } from '../../src/modules/wiki/api'

vi.mock('../../src/modules/wiki/api', () => ({ api: vi.fn(), message: String }))

it('memulihkan halaman yang dipilih tanpa menghapus permanen', async () => {
  vi.mocked(api).mockResolvedValueOnce([{ id: 3, title: 'Uji', space: 'Tim' }])
  const view = mount(Trash)
  await flushPromises()
  const restore = view.findAll('button').find(b => b.text() === 'Pulihkan')
  expect(restore).toBeDefined()
  await restore!.trigger('click')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('trash/3/restore', 'POST')
  expect(view.emitted('restored')).toEqual([[3]])
})
