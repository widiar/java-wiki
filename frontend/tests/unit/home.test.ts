import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import Wiki from '../../src/modules/wiki/Wiki.vue'
import { api } from '../../src/modules/wiki/api'

vi.mock('../../src/modules/wiki/api', () => ({ api: vi.fn(), message: String }))
it('lets a member customize Home without moving or deleting it', async () => {
  history.replaceState(null, '', '/')
  const home = { id: 0, title: 'Home', author: '', visibility: 'PUBLIC', modified: 'then',
    content: JSON.stringify({ type: 'doc', content: [{ type: 'paragraph' }] }) }
  vi.mocked(api).mockImplementation(async (path, method) => {
    if (path !== 'pages/0') return []
    return method === 'PUT' ? { ...home, title: 'Handbook', modified: 'now' } : home
  })
  const view = mount(Wiki, { props: { username: 'Team' } })
  await flushPromises()
  expect(view.get('article h1').text()).toBe('Home')
  expect(view.get('.page-fab').text()).toBe('Edit')
  expect(view.find("[data-visibility]").exists()).toBe(false)
  await view.get('[data-edit]').trigger('click')
  await view.get('.page-title').setValue('Handbook')
  await view.get('[data-save]').trigger('click')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('pages/0', 'PUT', expect.any(FormData))
  expect(view.get('article h1').text()).toBe('Handbook')
  expect(location.hash).toBe('')
  view.unmount()
})
