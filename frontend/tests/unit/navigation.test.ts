import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import Wiki from '../../src/modules/wiki/Wiki.vue'
import Page from '../../src/modules/wiki/Page.vue'
import Shell from '../../src/modules/platform/Shell.vue'
vi.mock('../../src/modules/wiki/api', () => ({
  api: async (url: string) => url === 'pages/7' ? { id: 7, title: 'Test', modified: '1' } : [],
  message: String,
}))
it('keeps the draft on Stay and asks before signing out', async () => {
  history.replaceState(null, '', '#page-7')
  const view = mount(Wiki, { props: { username: 'Sam' }, global: { stubs: { Page: true } } })
  await flushPromises()
  view.getComponent(Page).vm.$emit('dirty', true)
  history.replaceState(null, '', '#trash')
  window.dispatchEvent(new HashChangeEvent('hashchange'))
  await flushPromises()
  expect(location.hash).toBe('#page-7')
  await view.get('dialog button').trigger('click')
  expect(view.findComponent(Page).exists()).toBe(true)
  view.getComponent(Shell).vm.$emit('logout')
  await flushPromises()
  expect(view.emitted('logout')).toBeUndefined()
  await view.get('dialog .primary').trigger('click')
  expect(view.emitted('logout')).toHaveLength(1)
  view.unmount()
  history.replaceState(null, '', '/')
})
