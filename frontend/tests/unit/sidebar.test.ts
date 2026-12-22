import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, expect, it, vi } from 'vitest'
import Tree from '../../src/modules/wiki/Tree.vue'
import Wiki from '../../src/modules/wiki/Wiki.vue'
import Shell from '../../src/modules/platform/Shell.vue'
import { api, RequestError } from '../../src/modules/wiki/api'

vi.mock('../../src/modules/wiki/api', async importOriginal => ({
  ...await importOriginal<typeof import('../../src/modules/wiki/api')>(), api: vi.fn(),
}))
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

it('renames a space from its own actions and updates the sidebar', async () => {
  history.replaceState(null, '', '#/engineering/setup')
  vi.mocked(api).mockImplementation(async (path, method) => {
    if (path === 'spaces') return spaces
    if (path === 'pages') return pages
    if (path === 'pages/3') return { id: 3, title: 'Setup' }
    if (path === 'spaces/2' && method === 'PUT') return { id: 2, name: 'Roadmap', slug: 'roadmap' }
  })
  const view = mount(Wiki, { props: { username: 'Ana' }, global: { stubs: { Page: true } } })
  await flushPromises()
  await view.get('[aria-label="Space actions for Engineering"]').trigger('click')
  await view.findAll('dialog button').find(b => b.text() === 'Rename space')!.trigger('click')
  const input = view.get<HTMLInputElement>('dialog input')
  expect(input.element.value).toBe('Engineering')
  await input.setValue(' Roadmap ')
  await view.get('dialog form').trigger('submit')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('spaces/2', 'PUT', { name: 'Roadmap' })
  expect(view.findAll('.space-toggle')[1].text()).toBe('Roadmap')
  expect(location.hash).toBe('#/roadmap/setup')
  expect(view.find('dialog').exists()).toBe(false)
  view.unmount()
})

it('confirms deletion and keeps the space in the sidebar when the server rejects it', async () => {
  vi.mocked(api).mockImplementation(async path => {
    if (path === 'spaces') return spaces
    if (path === 'pages') return []
  })
  const view = mount(Wiki, { props: { username: 'Ana' }, global: { stubs: { Page: true } } })
  await flushPromises()
  await view.get('[aria-label="Space actions for Product"]').trigger('click')
  await view.findAll('dialog button').find(b => b.text() === 'Delete space')!.trigger('click')
  expect(view.get('dialog').text()).toContain('Product')
  expect(api).not.toHaveBeenCalledWith('spaces/1', 'DELETE')
  vi.mocked(api).mockRejectedValueOnce(new RequestError(409))
  await view.get('dialog .primary').trigger('click')
  await flushPromises()
  expect(view.get('dialog [role=alert]').text()).toContain('Data changed')
  expect(view.get('dialog').text()).toContain('Empty spaces are permanently deleted')
  vi.mocked(api).mockResolvedValueOnce({ permanent: true })
  expect(view.findAll('.space-toggle')).toHaveLength(2)
  await view.get('dialog .primary').trigger('click')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('spaces/1', 'DELETE')
  expect(view.text()).toContain('Space permanently deleted.')
  expect(view.findAll('.space-toggle')).toHaveLength(1)
  expect(view.get('.space-toggle').text()).toBe('Engineering')
  view.unmount()
})

it('protects an unsaved draft when moving its space to Trash', async () => {
  history.replaceState(null, '', '#page-1')
  vi.mocked(api).mockImplementation(async path => {
    if (path === 'spaces') return spaces
    if (path === 'pages') return pages
    if (path === 'pages/1') return { id: 1, title: 'Overview', modified: 'now' }
  })
  const view = mount(Wiki, { props: { username: 'Ana' }, global: { stubs: { Page: true } } })
  await flushPromises()
  view.getComponent({ name: 'Page' }).vm.$emit('dirty', true)
  await view.get('[aria-label="Space actions for Product"]').trigger('click')
  await view.findAll('dialog button').find(b => b.text() === 'Delete space')!.trigger('click')
  expect(view.get('dialog .primary').attributes('disabled')).toBeDefined()
  expect(view.get('dialog [role=alert]').text()).toContain('Save or discard')
  view.unmount()
})

it('drags a page onto a different space and reorders spaces by their row edges', async () => {
  const view = mount(Tree, { props: { pages, spaces, username: 'Ana' } })
  await view.get('.space-toggle').trigger('click')
  const rows = view.findAll('.tree-row')
  const dataTransfer = { setData: vi.fn() }
  await rows[1].trigger('dragstart', { dataTransfer })
  await rows[2].trigger('dragover', { dataTransfer })
  expect(rows[2].attributes('data-drop')).toBe('inside')
  await rows[2].trigger('drop', { dataTransfer })
  expect(view.emitted('move')).toEqual([[{ id: 1, space: 2, parent: null, before: null }]])
  vi.spyOn(rows[0].element, 'getBoundingClientRect').mockReturnValue(new DOMRect(0, 0, 200, 40))
  await rows[2].trigger('dragstart', { dataTransfer })
  await rows[0].trigger('drop', { dataTransfer, clientY: 5 })
  expect(view.emitted('reorder')).toEqual([[2, 1]])
  view.unmount()
})

it('keeps the current page and updates its URL after moving an ancestor', async () => {
  history.replaceState(null, '', '#/engineering/setup')
  let moved = false
  vi.mocked(api).mockImplementation(async path => {
    if (path === 'spaces') return spaces
    if (path === 'pages') return moved ? pages.map(p => ({ ...p, space: 1, spaceSlug: 'product' })) : pages
    if (path === 'pages/3') return { id: 3, title: 'Setup', modified: 'now' }
    if (path === 'pages/2/move') moved = true
  })
  const view = mount(Wiki, { props: { username: 'Ana' }, global: { stubs: { Page: true } } })
  await flushPromises()
  view.getComponent(Tree).vm.$emit('move', { id: 2, space: 1, parent: null, before: null })
  await flushPromises()
  expect(api).toHaveBeenCalledWith('pages/2/move', 'POST', { space: 1, parent: null, before: null })
  expect(location.hash).toBe('#/product/setup')
  expect(view.get('[aria-current=page][href="#/product/setup"]').text()).toContain('Setup')
  view.unmount()
})

it('offers icons and a destination space in the page actions dialog', async () => {
  vi.mocked(api).mockImplementation(async path => {
    if (path === 'spaces') return spaces
    if (path === 'pages') return pages
  })
  const view = mount(Wiki, { props: { username: 'Ana' }, global: { stubs: { Page: true } } })
  await flushPromises()
  await view.get('.space-toggle').trigger('click')
  await view.get('[aria-label="Actions for Overview"]').trigger('click')
  expect(view.find('dialog h2 svg').exists()).toBe(true)
  const move = view.findAll('dialog button').find(b => b.text() === 'Move')!
  expect(move.find('svg').exists()).toBe(true)
  await move.trigger('click')
  await view.get('dialog [aria-label="Space"]').trigger('click')
  await view.findAll('dialog [role=option]').find(o => o.text() === 'Engineering')!.trigger('click')
  await view.get('dialog [aria-label="Destination"]').trigger('click')
  await view.findAll('dialog [role=option]').find(o => o.text() === 'Guide')!.trigger('click')
  await view.get('dialog form').trigger('submit')
  expect(api).toHaveBeenCalledWith('pages/1/move', 'POST', { space: 2, parent: 2, before: null })
  view.unmount()
})

it('keeps account actions available with the sidebar hidden and dismisses the menu', async () => {
  const view = mount(Shell, { props: { username: 'Ana' }, attachTo: document.body })
  const profile = view.get('button[aria-label="User profile"]')
  await view.get('[aria-controls=sidebar]').trigger('click')
  await profile.trigger('click')
  expect(view.get('.header-menu strong').text()).toBe('Ana')
  await view.get('.change-password').trigger('keydown', { key: 'Escape' })
  expect(document.activeElement).toBe(profile.element)
  expect(profile.attributes('aria-expanded')).toBe('false')
  await profile.trigger('click')
  await view.get('main').trigger('pointerdown')
  expect(view.find('.header-menu').exists()).toBe(false)
  await profile.trigger('click')
  await view.get('.header-menu button:last-child').trigger('click')
  expect(view.emitted('logout')).toHaveLength(1)
  view.unmount()
})

it('changes a page or space icon from the picker and restores the default', async () => {
  vi.mocked(api).mockImplementation(async path => {
    if (path === 'spaces') return structuredClone(spaces)
    if (path === 'pages') return structuredClone(pages)
  })
  const IconDialog = { name: 'IconDialog', props: ['name', 'icon'], emits: ['pick', 'close'], template: '<div />' }
  const view = mount(Wiki, { props: { username: 'Ana' }, global: { stubs: { Page: true, IconDialog } } })
  await flushPromises()
  await view.findAll('.space-toggle')[0].trigger('click')
  for (const [name, path] of [['Product', 'spaces/1/icon'], ['Overview', 'pages/1/icon']]) {
    const button = view.get(`[aria-label="Change icon for ${name}"]`)
    for (const icon of ['🚀', null]) {
      await button.trigger('click')
      view.getComponent(IconDialog).vm.$emit('pick', icon)
      await flushPromises()
      expect(api).toHaveBeenCalledWith(path, 'PUT', { icon })
      expect(button.text()).toBe(icon ?? '')
      expect(button.find('svg').exists()).toBe(!icon)
      expect(view.findComponent(IconDialog).exists()).toBe(false)
    }
  }
  view.unmount()
  const guest = mount(Tree, { props: { spaces: [{ ...spaces[0], icon: '🚀' }], pages } })
  expect(guest.get('.space-toggle').text()).toContain('🚀')
  expect(guest.find('.tree-icon').exists()).toBe(false)
  guest.unmount()
})
