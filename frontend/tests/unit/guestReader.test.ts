import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import App from '../../src/App.vue'
import { api } from '../../src/modules/wiki/api'

vi.mock('../../src/modules/identity/session', () => ({ currentUser: async () => null }))
vi.mock('../../src/modules/wiki/api', () => ({ api: vi.fn(), message: String }))

it('renders a direct public URL without editing, and clears stale content on a miss', async () => {
  history.replaceState(null, '', '#page-4')
  vi.mocked(api).mockImplementation(async (url: string) => {
    if (url === 'public/pages/4') return { id: 4, title: 'Shared', content: '{"type":"doc","content":[{"type":"paragraph"}]}' }
    if (url === 'public/pages/3') throw new Error('Missing')
    return []
  })
  const view = mount(App)
  await flushPromises()
  expect(view.text()).toContain('Shared')
  expect(view.text()).toContain('Sign in')
  expect(view.text()).not.toContain('Edit')
  expect(view.find('[contenteditable=true]').exists()).toBe(false)
  history.replaceState(null, '', '#page-3')
  window.dispatchEvent(new Event('hashchange'))
  await flushPromises()
  expect(view.text()).not.toContain('Shared')
  expect(view.get('[role=alert]').text()).toContain('Missing')
  view.unmount()
  history.replaceState(null, '', '/')
})

it('lists only the spaces returned for the public tree', async () => {
  vi.mocked(api).mockResolvedValue([{ space: 8, spaceName: 'Visible space', id: 1, title: 'Guide', parent: null }])
  const view = mount(App)
  await flushPromises()
  expect(view.text()).toContain('Visible space')
  await view.get('.space-toggle').trigger('click')
  expect(view.find('.row-action').exists()).toBe(false)
  expect(view.get('a[href="#page-1"]').text()).toBe('Guide')
  view.unmount()
})

it('offers an explicit return from sign-in', async () => {
  const view = mount(App)
  await flushPromises()
  await view.get('footer button').trigger('click')
  expect(view.find('input[name=username]').exists()).toBe(true)
  await view.get('.login .back').trigger('click')
  expect(view.text()).toContain('Sign in')
  view.unmount()
})

it('does not retain a page after a public reference is revoked while away', async () => {
  history.replaceState(null, '', '#page-9')
  vi.mocked(api).mockResolvedValueOnce([]).mockResolvedValueOnce({ id: 9, title: 'Revoked', content: '{"type":"doc","content":[{"type":"paragraph"}]}' })
    .mockResolvedValueOnce([]).mockRejectedValueOnce(new Error('Not found'))
  const view = mount(App)
  await flushPromises()
  expect(view.text()).toContain('Revoked')
  window.dispatchEvent(new Event('pageshow'))
  await flushPromises()
  expect(view.text()).not.toContain('Revoked')
  view.unmount()
  history.replaceState(null, '', '/')
})

it('renders the shared Home content read-only at the site root', async () => {
  history.replaceState(null, '', '/')
  vi.mocked(api).mockImplementation(async url => url === 'public/pages/0' ? {
    id: 0, title: 'Team portal', content: JSON.stringify({ type: 'doc', content: [
      { type: 'paragraph', content: [{ type: 'text', text: 'Team news' }] },
    ] }),
  } : [])
  const view = mount(App)
  await flushPromises()
  expect(view.get('article h1').text()).toBe('Team portal')
  expect(view.get('.tiptap').text()).toContain('Team news')
  expect(view.find('[data-edit], [contenteditable=true]').exists()).toBe(false)
  view.unmount()
})

it('shows the admin restriction and opens sign-in when a guest clicks blurred text', async () => {
  history.replaceState(null, '', '/')
  vi.mocked(api).mockImplementation(async url => url === 'public/pages/0' ? {
    id: 0, title: 'Portal', content: JSON.stringify({ type: 'doc', content: [
      { type: 'paragraph', content: [{ type: 'text', text: '••••••••', marks: [{ type: 'blur' }] }] },
    ] }),
  } : [])
  const view = mount(App)
  await flushPromises()
  await view.get('[data-blur]').trigger('click')
  expect(view.get('dialog').text()).toContain('Only administrators')
  expect(view.find('[data-visible]').exists()).toBe(false)
  await view.get('dialog button.primary').trigger('click')
  expect(view.find('input[name=username]').exists()).toBe(true)
  view.unmount()
})
