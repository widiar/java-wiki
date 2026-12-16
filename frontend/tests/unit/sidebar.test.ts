import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, expect, it, vi } from 'vitest'
import Tree from '../../src/modules/wiki/Tree.vue'
import Wiki from '../../src/modules/wiki/Wiki.vue'
import Shell from '../../src/modules/platform/Shell.vue'
import { api } from '../../src/modules/wiki/api'

vi.mock('../../src/modules/wiki/api', () => ({ api: vi.fn(), message: String }))
const spaces = [{ id: 1, name: 'Product' }, { id: 2, name: 'Engineering' }]
const pages = [
  { id: 1, space: 1, title: 'Overview', parent: null },
  { id: 2, space: 2, title: 'Guide', parent: null },
  { id: 3, space: 2, title: 'Setup', parent: 2, slug: 'setup', spaceSlug: 'engineering' },
]
beforeEach(() => {
  localStorage.clear()
  history.replaceState(null, '', '/')
  vi.resetAllMocks()
})

it('renders only open branches, remembers them per member and reveals a direct link', async () => {
  const open = (username: string, active?: number) => mount(Tree, { props: { pages, spaces, username, active } })
  const view = open('Ana')
  expect(view.findAll('a')).toHaveLength(0)
  await view.findAll('.space-toggle')[1].trigger('click')
  expect(view.findAll('a')).toHaveLength(1)
  await view.get('[aria-label="Toggle Guide"]').trigger('click')
  expect(view.findAll('a')).toHaveLength(2)
  view.unmount()
  const next = open('Ana')
  expect(next.findAll('a')).toHaveLength(2)
  next.unmount()
  const other = open('Sam')
  expect(other.findAll('a')).toHaveLength(0)
  await other.setProps({ active: 3 })
  await flushPromises()
  expect(other.get('[aria-current=page]').text()).toBe('Setup')
  expect(other.text()).not.toContain('Overview')
  other.unmount()
})

it('searches the supplied tree by title or space with Ctrl+K and routes to the selected slug', async () => {
  const view = mount(Shell, { props: { spaces, pages } })
  await view.get('[aria-controls=sidebar]').trigger('click')
  window.dispatchEvent(new KeyboardEvent('keydown', { key: 'k', ctrlKey: true }))
  await flushPromises()
  const input = view.get('input[type=search]')
  await input.setValue('setup')
  expect(view.findAll('[role=option]')).toHaveLength(1)
  await input.setValue('engineering')
  expect(view.findAll('[role=option]')).toHaveLength(2)
  await input.trigger('keydown', { key: 'ArrowDown' })
  await input.trigger('keydown', { key: 'Enter' })
  expect(location.hash).toBe('#/engineering/setup')
  expect(view.find('dialog').exists()).toBe(false)
  view.unmount()
  history.replaceState(null, '', '/')
})

it('remembers the sidebar width and bounds keyboard resizing', async () => {
  const view = mount(Shell)
  const handle = view.get('[role=separator]')
  await handle.trigger('keydown', { key: 'ArrowRight' })
  expect(handle.attributes('aria-valuenow')).toBe('272')
  view.unmount()
  const next = mount(Shell)
  expect(next.get('[role=separator]').attributes('aria-valuenow')).toBe('272')
  next.unmount()
})

it('deletes the requested sidebar page while keeping another open', async () => {
  vi.mocked(api).mockImplementation(async path => {
    if (path === 'spaces') return spaces
    if (path === 'pages') return pages
    if (path === 'pages/0') return { id: 0, title: 'Home', modified: 'now' }
  })
  const view = mount(Wiki, { props: { username: 'Ana' }, global: { stubs: { Page: true } } })
  await flushPromises()
  await view.get('.space-toggle').trigger('click')
  await view.get('[aria-label="Actions for Overview"]').trigger('click')
  await view.findAll('dialog button').find(b => b.text() === 'Delete')!.trigger('click')
  expect(view.get('dialog').text()).toContain('Overview')
  await view.get('dialog .primary').trigger('click')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('pages/1', 'DELETE')
  expect(location.hash).toBe('')
  expect(view.find('[aria-label="Actions for Overview"]').exists()).toBe(false)
  view.unmount()
})
